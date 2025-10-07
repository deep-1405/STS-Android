package com.example.sts_offline_pipeline

import android.content.Context
import android.util.Log
import com.example.stsofflinepipeline.Config
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class STTModelManager(private val context: Context) {

    companion object {
        private const val TAG = "STTModelManager"
    }

    private var recognizer: OfflineRecognizer? = null

    // Copy model directory from assets to internal storage
    private fun copyModelDirectory(modelBasePath: String): String {
        val modelName = modelBasePath.substringAfterLast("/")
        val destModelDir = File(context.filesDir, modelBasePath)

        if (destModelDir.exists() && destModelDir.listFiles()?.isNotEmpty() == true) {
            Log.d(TAG, "Model already exists: ${destModelDir.absolutePath}")
            return destModelDir.absolutePath
        }

        Log.d(TAG, "Copying STT model: $modelBasePath")
        destModelDir.mkdirs()

        copyAssetFolder(modelBasePath, destModelDir)

        return destModelDir.absolutePath
    }

    // Recursively copy assets folder
    private fun copyAssetFolder(assetPath: String, destDir: File) {
        val assetManager = context.assets

        try {
            val files = assetManager.list(assetPath) ?: emptyArray()

            if (files.isEmpty()) {
                assetManager.open(assetPath).use { input ->
                    val destFile = File(destDir.parent, destDir.name)
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
            } else {
                for (filename in files) {
                    val subAssetPath = "$assetPath/$filename"
                    val subDestDir = File(destDir, filename)

                    val subFiles = assetManager.list(subAssetPath) ?: emptyArray()

                    if (subFiles.isEmpty()) {
                        assetManager.open(subAssetPath).use { input ->
                            FileOutputStream(subDestDir).use { output ->
                                input.copyTo(output)
                            }
                        }
                    } else {
                        subDestDir.mkdirs()
                        copyAssetFolder(subAssetPath, subDestDir)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error copying asset folder: $assetPath", e)
        }
    }

    // Initialize Whisper model for STT
    suspend fun initializeModel() = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Initializing Whisper STT model...")

            val modelDir = copyModelDirectory(Config.ModelPaths.WHISPER_TINY_EN)

            // Create Whisper model config
            val whisperConfig = OfflineWhisperModelConfig(
                encoder = "$modelDir/base-encoder.onnx",
                decoder = "$modelDir/base-decoder.onnx",
                language = ""
            )

            val modelConfig = OfflineModelConfig(
                whisper = whisperConfig,
                numThreads = Config.NUM_THREADS,
                debug = false,
                provider = "cpu",
                modelType = "whisper",
                tokens = "$modelDir/base-tokens.txt"
            )

            val recognizerConfig = OfflineRecognizerConfig(
                featConfig = FeatureConfig(
                    sampleRate = Config.TARGET_SAMPLE_RATE,
                    featureDim = 80
                ),
                modelConfig = modelConfig
            )

            recognizer = OfflineRecognizer(null, recognizerConfig)

            Log.d(TAG, "Whisper STT model initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing STT model", e)
            throw e
        }
    }

    // Data class to hold transcription results
    data class TranscriptionResult(
        val text: String,
        val language: String
    )

    private fun detectLanguageFromText(text: String): String {
        if (text.isEmpty()) return "unknown"

        return when {
            // Check for Chinese characters
            text.any { it in '\u4E00'..'\u9FFF' } -> "zh"

            // Check for Japanese characters (Hiragana, Katakana, Kanji)
            text.any {
                it in '\u3040'..'\u309F' || // Hiragana
                        it in '\u30A0'..'\u30FF' || // Katakana
                        it in '\u4E00'..'\u9FFF'    // Kanji
            } -> "ja"

            // Check for Korean characters
            text.any { it in '\uAC00'..'\uD7AF' } -> "ko"

            // Check for Arabic characters
            text.any { it in '\u0600'..'\u06FF' } -> "ar"

            // Check for Cyrillic (Russian)
            text.any { it in '\u0400'..'\u04FF' } -> "ru"

            // Check for common Spanish words/accents
            text.contains(Regex("[áéíóúñ¿¡]", RegexOption.IGNORE_CASE)) -> "es"

            // Check for common French accents
            text.contains(Regex("[àâæçéèêëïîôùûü]", RegexOption.IGNORE_CASE)) -> "fr"

            // Default to English for Latin script
            text.all { it.isLetter() && it in 'A'..'z' } -> "en"

            else -> "unknown"
        }
    }

    fun transcribe(audioData: FloatArray, sampleRate: Int = Config.TARGET_SAMPLE_RATE): TranscriptionResult {
        val recognizer = this.recognizer ?: run {
            Log.e(TAG, "Recognizer not initialized")
            return TranscriptionResult("", "unknown")
        }

        try {
            Log.d(TAG, "Creating stream for transcription...")
            val stream = recognizer.createStream()

            if (stream == null) {
                Log.e(TAG, "Failed to create stream - returned null")
                return TranscriptionResult("", "unknown")
            }

            Log.d(TAG, "Accepting waveform, samples: ${audioData.size}")
            stream.acceptWaveform(audioData, sampleRate)

            Log.d(TAG, "Decoding...")
            recognizer.decode(stream)

            val result = recognizer.getResult(stream)
            val text = result.text.trim()
            Log.d(TAG, "Result: \"$result\" \n\n")
            val detectedLang = result.lang

            Log.d(TAG, "Transcription result: \"$text\" (Detected: $detectedLang)")

            stream.release()

            return TranscriptionResult(text, detectedLang)
        } catch (e: Exception) {
            Log.e(TAG, "Error during transcription", e)
            e.printStackTrace()
            return TranscriptionResult("", "unknown")
        }
    }

    // Release resources
    fun release() {
        Log.d(TAG, "Releasing STT recognizer")
        recognizer?.release()
    }
}