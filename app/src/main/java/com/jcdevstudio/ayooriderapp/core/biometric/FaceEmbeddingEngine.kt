package com.jcdevstudio.ayooriderapp.core.biometric

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

class FaceEmbeddingEngine(context: Context) : Closeable {
    private val interpreter: Interpreter

    init {
        val modelBytes = context.assets.open(MODEL_FILE).use { it.readBytes() }
        val modelBuffer = ByteBuffer.allocateDirect(modelBytes.size)
            .order(ByteOrder.nativeOrder())
            .apply {
                put(modelBytes)
                rewind()
            }
        interpreter = Interpreter(modelBuffer, Interpreter.Options().apply { setNumThreads(4) })
        val inputShape = interpreter.getInputTensor(0).shape()
        val outputShape = interpreter.getOutputTensor(0).shape()
        require(inputShape.contentEquals(intArrayOf(1, INPUT_SIZE, INPUT_SIZE, 3))) {
            "Unsupported face model input: ${inputShape.contentToString()}"
        }
        require(outputShape.contentEquals(intArrayOf(1, EMBEDDING_SIZE))) {
            "Unsupported face model output: ${outputShape.contentToString()}"
        }
    }

    @Synchronized
    fun embed(alignedFace: Bitmap): FloatArray {
        val scaled = if (alignedFace.width == INPUT_SIZE && alignedFace.height == INPUT_SIZE) {
            alignedFace
        } else {
            Bitmap.createScaledBitmap(alignedFace, INPUT_SIZE, INPUT_SIZE, true)
        }
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        scaled.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        val input = ByteBuffer.allocateDirect(INPUT_SIZE * INPUT_SIZE * 3 * 4)
            .order(ByteOrder.nativeOrder())
        pixels.forEach { pixel ->
            input.putFloat((((pixel shr 16) and 0xFF) - 127.5f) / 127.5f)
            input.putFloat((((pixel shr 8) and 0xFF) - 127.5f) / 127.5f)
            input.putFloat(((pixel and 0xFF) - 127.5f) / 127.5f)
        }
        input.rewind()
        val output = Array(1) { FloatArray(EMBEDDING_SIZE) }
        interpreter.run(input, output)
        if (scaled !== alignedFace) scaled.recycle()
        return l2Normalize(output[0])
    }

    override fun close() = interpreter.close()

    private fun l2Normalize(values: FloatArray): FloatArray {
        var sum = 0.0
        values.forEach { sum += it.toDouble() * it.toDouble() }
        val norm = sqrt(sum).toFloat().coerceAtLeast(1e-12f)
        return FloatArray(values.size) { index -> values[index] / norm }
    }

    private companion object {
        const val MODEL_FILE = "mobilefacenet.tflite"
        const val INPUT_SIZE = 112
        const val EMBEDDING_SIZE = 192
    }
}
