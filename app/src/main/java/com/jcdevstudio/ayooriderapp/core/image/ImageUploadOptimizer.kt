package com.jcdevstudio.ayooriderapp.core.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import java.io.ByteArrayOutputStream

object ImageUploadOptimizer {
    fun toWebp(input: ByteArray, maxSide: Int = 1600, quality: Int = 80): ByteArray {
        require(input.isNotEmpty()) { "Unable to read selected image." }
        val safeMaxSide: Int = maxSide.coerceIn(256, 2400)
        val safeQuality: Int = quality.coerceIn(55, 92)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(input, 0, input.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported image file." }

        var sampleSize: Int = 1
        while (maxOf(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > safeMaxSide * 2) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded: Bitmap = BitmapFactory.decodeByteArray(input, 0, input.size, options)
            ?: throw IllegalArgumentException("Unsupported image file.")

        val largest: Int = maxOf(decoded.width, decoded.height)
        val scaled: Bitmap = if (largest > safeMaxSide) {
            val ratio: Float = safeMaxSide.toFloat() / largest.toFloat()
            val width: Int = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val height: Int = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, width, height, true)
        } else decoded

        val output = ByteArrayOutputStream()
        val format: Bitmap.CompressFormat = if (Build.VERSION.SDK_INT >= 30) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val ok: Boolean = scaled.compress(format, safeQuality, output)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        require(ok) { "Unable to optimize image." }
        val result: ByteArray = output.toByteArray()
        require(result.isNotEmpty()) { "Unable to optimize image." }
        return result
    }
}
