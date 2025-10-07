package com.example.stsofflinepipeline

import android.util.Log
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

class TranslationService {

    companion object {
        private const val TAG = "TranslationService"
    }

    private var translator: Translator? = null

    // ✅ Called once on app startup to download model offline
    suspend fun downloadModels(sourceLang: String, targetLang: String = TranslateLanguage.ENGLISH) {
        try {
            val source = TranslateLanguage.fromLanguageTag(sourceLang) ?: return
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(targetLang)
                .build()

            val client = Translation.getClient(options)

//            val conditions = DownloadConditions.Builder().requireWifi().build()
            val conditions = DownloadConditions.Builder().build()


            // In TranslationService.kt, inside downloadModels():
            Log.d(TAG, "Checking translation model for $sourceLang → $targetLang")

            try {
                val downloadTask = client.downloadModelIfNeeded(conditions)
                downloadTask.await()  // Completes when model is ready (downloaded or already present)

                // ✅ Model is now ready—log success (can't easily distinguish download vs. skip without extra checks)
                Log.d(TAG, "✅ Translation model ready for $sourceLang → $targetLang (downloaded if needed)")
                translator = client
            } catch (e: Exception) {
                Log.e(TAG, "❌ Failed to ensure translation model: ${e.message}", e)
            }

        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to download translation model: ${e.message}", e)
        }
    }

    // ✅ Use this to translate any text after model is downloaded
    suspend fun translateToEnglish(text: String, sourceLang: String): String {
        return try {
            if (translator == null) {
                downloadModels(sourceLang)
            }
            translator?.translate(text)?.await() ?: ""
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed: ${e.message}", e)
            ""
        }
    }

    fun close() {
        translator?.close()
        translator = null
    }

    // Optional: your existing Ollama check (stub)
    fun checkOllamaAvailable(): Boolean {
        // Replace this with actual network check to Ollama server if needed
        return false
    }
}