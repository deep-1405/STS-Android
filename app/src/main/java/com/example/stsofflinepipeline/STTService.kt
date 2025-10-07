package com.example.sts_offline_pipeline

import android.content.Context
import android.util.Log
import com.example.stsofflinepipeline.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class STTService(context: Context) {

    companion object {
        private const val TAG = "STTService"
    }

    private val sttModelManager = STTModelManager(context)

    suspend fun initialize() = withContext(Dispatchers.IO) {
        Log.d(TAG, "Initializing STT Service...")
        sttModelManager.initializeModel()
    }

    // Return TranscriptionResult instead of just String
    suspend fun transcribe(
        audioData: FloatArray,
        sampleRate: Int = Config.TARGET_SAMPLE_RATE
    ): STTModelManager.TranscriptionResult = withContext(Dispatchers.IO) {
        sttModelManager.transcribe(audioData, sampleRate)
    }

    fun release() {
        sttModelManager.release()
    }
}