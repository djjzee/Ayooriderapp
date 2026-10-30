package com.jcdevstudio.ayooriderapp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jcdevstudio.ayooriderapp.core.biometric.FaceEmbeddingEngine
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FaceEmbeddingEngineInstrumentedTest {
    @Test
    fun liteRtModelLoadsOnAndroid() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        FaceEmbeddingEngine(context).use { }
    }
}
