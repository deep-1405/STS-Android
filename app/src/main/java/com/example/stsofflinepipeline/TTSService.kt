package com.example.sts_offline_pipeline
import android.content.Context
import android.util.Log
import com.example.stsofflinepipeline.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class TTSService(context: Context) {

    companion object {
        private const val TAG = "TTSService"
    }

    private val ttsModelManager = TTSModelManager(context)
    private val applicationContext = context.applicationContext

    suspend fun initialize() = withContext(Dispatchers.IO) {
        Log.d(TAG, "Initializing TTS Service...")
        ttsModelManager.initializeModels()
    }

    suspend fun generateSpeech(
        text: String,
        language: String,
        outputFile: File? = null
    ): File? = withContext(Dispatchers.IO) {

        if (text.isEmpty()) {
            Log.w(TAG, "Empty text provided")
            return@withContext null
        }

        val audio = ttsModelManager.generateSpeech(
            text = text,
            language = language,
            speed = Config.TTS_SPEED
        )

        if (audio == null) {
            Log.e(TAG, "Failed to generate audio")
            return@withContext null
        }

        val file = outputFile ?: File(
            applicationContext.filesDir,
            "tts_output_${System.currentTimeMillis()}.wav"
        )

        AudioUtils.saveToWavFile(audio, file)
        return@withContext file
    }

    suspend fun generateAndPlaySpeech(
        text: String,
        language: String
    ) = withContext(Dispatchers.IO) {
        val audio = ttsModelManager.generateSpeech(text, language)
        audio?.let {
            AudioUtils.playAudio(audio)
        }
    }

    fun release() {
        ttsModelManager.release()
    }
}