package com.example.sts_offline_pipeline

import android.content.Context
import android.util.Log
import com.example.stsofflinepipeline.Config
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.io.FileOutputStream

class TTSModelManager(private val context: Context) {

    companion object {
        private const val TAG = "TTSModelManager"
    }

    private var enTts: OfflineTts? = null
    private var esTts: OfflineTts? = null
    private var frTts: OfflineTts? = null
    private var zhCnTts: OfflineTts? = null
    private var koTts: OfflineTts? = null

    // Copy entire model directory from assets to internal storage
    private fun copyModelDirectory(modelBasePath: String): String {
        val modelName = modelBasePath.substringAfterLast("/")
        val destModelDir = File(context.filesDir, modelBasePath)

        // If already copied, return the path
        if (destModelDir.exists() && destModelDir.listFiles()?.isNotEmpty() == true) {
            Log.d(TAG, "Model already exists: ${destModelDir.absolutePath}")
            return destModelDir.absolutePath
        }

        Log.d(TAG, "Copying model: $modelBasePath")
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
                // It's a file, copy it
                assetManager.open(assetPath).use { input ->
                    val destFile = File(destDir.parent, destDir.name)
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
            } else {
                // It's a directory, recurse
                for (filename in files) {
                    val subAssetPath = "$assetPath/$filename"
                    val subDestDir = File(destDir, filename)

                    val subFiles = assetManager.list(subAssetPath) ?: emptyArray()

                    if (subFiles.isEmpty()) {
                        // It's a file
                        assetManager.open(subAssetPath).use { input ->
                            FileOutputStream(subDestDir).use { output ->
                                input.copyTo(output)
                            }
                        }
                    } else {
                        // It's a directory
                        subDestDir.mkdirs()
                        copyAssetFolder(subAssetPath, subDestDir)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error copying asset folder: $assetPath", e)
        }
    }

    // Create TTS configuration for VITS models
    private fun createVitsConfig(modelBasePath: String, modelFileName: String): OfflineTtsConfig {
        val modelDir = copyModelDirectory(modelBasePath)

        val vitsModelConfig = OfflineTtsVitsModelConfig(
            model = "$modelDir/$modelFileName.onnx",
            lexicon = "",
            tokens = "$modelDir/tokens.txt",
            dataDir = "$modelDir/espeak-ng-data",
            dictDir = ""
        )

        val modelConfig = OfflineTtsModelConfig(
            vits = vitsModelConfig,
            numThreads = Config.NUM_THREADS,
            debug = false,
            provider = "cpu"
        )

        return OfflineTtsConfig(
            model = modelConfig,
            ruleFsts = "",
            maxNumSentences = 1
        )
    }

    // Initialize all TTS models
    fun initializeModels() {
        try {
            Log.d(TAG, "Initializing TTS models...")

            // Initialize English TTS
            Log.d(TAG, "Loading English model...")
            val enConfig = createVitsConfig(
                Config.ModelPaths.EN_VITS,
                "en_US-amy-medium"
            )
            enTts = OfflineTts(null, enConfig)  // ← Changed: null instead of context.assets
            Log.d(TAG, "English model loaded")

            // Initialize Spanish TTS
            Log.d(TAG, "Loading Spanish model...")
            val esConfig = createVitsConfig(
                Config.ModelPaths.ES_VITS,
                "es_MX-claude-high"
            )
            esTts = OfflineTts(null, esConfig)  // ← Changed: null instead of context.assets
            Log.d(TAG, "Spanish model loaded")

            // Initialize French TTS
            Log.d(TAG, "Loading French model...")
            val frConfig = createVitsConfig(
                Config.ModelPaths.FR_VITS,
                "fr_FR-siwis-medium"
            )
            frTts = OfflineTts(null, frConfig)  // ← Changed: null instead of context.assets
            Log.d(TAG, "French model loaded")

            // Initialize Chinese TTS
            Log.d(TAG, "Loading Chinese model...")
            val zhConfig = createVitsConfig(
                Config.ModelPaths.ZH_CN_VITS,
                "zh_CN-huayan-medium"
            )
            zhCnTts = OfflineTts(null, zhConfig)  // ← Changed: null instead of context.assets
            Log.d(TAG, "Chinese model loaded")

            // Initialize Chinese TTS
            Log.d(TAG, "Loading Korean model...")
            val koConfig = createVitsConfig(
                Config.ModelPaths.KO_VITS,
                "ko_KO-kss_low"
            )
            koTts = OfflineTts(null, koConfig)  // ← Changed: null instead of context.assets
            Log.d(TAG, "Korean model loaded")

            Log.d(TAG, "All TTS models initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing TTS models", e)
            throw e
        }
    }

    // Get appropriate TTS model for language
    fun getTtsModel(language: String): OfflineTts? {
        return when (language.lowercase()) {
            "en" -> enTts
            "es" -> esTts
            "fr" -> frTts
            "zh" -> zhCnTts
            "ko" -> koTts
            else -> null
        }
    }

    // Generate speech from text
    fun generateSpeech(
        text: String,
        language: String,
        speed: Float = Config.TTS_SPEED
    ): GeneratedAudio? {
        if (text.isEmpty()) {
            Log.w(TAG, "Empty text provided for TTS")
            return null
        }

        val ttsModel = getTtsModel(language)
        if (ttsModel == null) {
            Log.e(TAG, "No TTS model available for language: $language")
            return null
        }

        return try {
            Log.d(TAG, "Generating speech for: $text (lang: $language)")
            val audio = ttsModel.generate(
                text = text,
                sid = 0,
                speed = speed
            )
            Log.d(TAG, "Speech generated successfully")
            audio
        } catch (e: Exception) {
            Log.e(TAG, "Error generating speech", e)
            null
        }
    }

    // Clean up resources
    fun release() {
        Log.d(TAG, "Releasing TTS models")
        enTts?.release()
        esTts?.release()
        frTts?.release()
        zhCnTts?.release()
    }
}