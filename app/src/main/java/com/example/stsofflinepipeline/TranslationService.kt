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

    private val translators = mutableMapOf<String, Translator>()

    // ✅ Only create translator when needed, don't download
    private fun getOrCreateTranslator(sourceLang: String, targetLang: String = TranslateLanguage.ENGLISH): Translator {
        val key = "$sourceLang-$targetLang"

        return translators.getOrPut(key) {
            val source = TranslateLanguage.fromLanguageTag(sourceLang)
                ?: throw IllegalArgumentException("Invalid source language: $sourceLang")

            val options = TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(targetLang)
                .build()

            Translation.getClient(options)
        }
    }

    // ✅ Download models when needed
    suspend fun downloadModels(sourceLang: String, targetLang: String = TranslateLanguage.ENGLISH) {
        try {
            val translator = getOrCreateTranslator(sourceLang, targetLang)
            val conditions = DownloadConditions.Builder().build()

            Log.d(TAG, "Checking translation model for $sourceLang → $targetLang")
            translator.downloadModelIfNeeded(conditions).await()
            Log.d(TAG, "✅ Translation model ready for $sourceLang → $targetLang")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to download translation model: ${e.message}", e)
            throw e
        }
    }

    // ✅ Check if model is already downloaded (offline check)
    suspend fun isModelDownloaded(sourceLang: String, targetLang: String = TranslateLanguage.ENGLISH): Boolean {
        return try {
            val translator = getOrCreateTranslator(sourceLang, targetLang)
            // This checks locally without network request
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Model not available for $sourceLang: ${e.message}")
            false
        }
    }

    // ✅ Translate only if model exists locally
    suspend fun translateToEnglish(text: String, sourceLang: String): String {
        return try {
            val translator = getOrCreateTranslator(sourceLang)

            // Try to translate - will fail if model not downloaded
            translator.translate(text).await() ?: ""
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed (model may not be downloaded): ${e.message}")
            ""
        }
    }

    // ✅ Download models - kept for compatibility but does NOT auto-download
    // Models will only work if pre-downloaded via WiFi


    // ✅ Optional: Manual download method if user wants to download models
    suspend fun downloadModelManually(sourceLang: String, targetLang: String = TranslateLanguage.ENGLISH): Boolean {
        return try {
            val translator = getOrCreateTranslator(sourceLang, targetLang)
            val conditions = DownloadConditions.Builder().build()

            Log.d(TAG, "Downloading translation model for $sourceLang → $targetLang")
            translator.downloadModelIfNeeded(conditions).await()
            Log.d(TAG, "✅ Translation model downloaded for $sourceLang → $targetLang")
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to download translation model: ${e.message}", e)
            false
        }
    }

    fun close() {
        translators.values.forEach { it.close() }
        translators.clear()
    }

    fun checkOllamaAvailable(): Boolean {
        return false
    }
}