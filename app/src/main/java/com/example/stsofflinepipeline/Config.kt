// In Config.kt
package com.example.stsofflinepipeline

object Config {
    const val NUM_THREADS = 4
    const val TARGET_SAMPLE_RATE = 16000

    // Supported languages
    val SUPPORTED_LANGUAGES = setOf("en", "es", "fr", "zh", "ja", "ko")

    // TTS Model paths (relative to assets) - Keep as-is
    object ModelPaths {
        const val EN_VITS = "models/vits-piper-en_US-amy-medium"
        const val ES_VITS = "models/vits-piper-es_MX-claude-high"
        const val FR_VITS = "models/vits-piper-fr_FR-siwis-medium"
        const val ZH_CN_VITS = "models/vits-piper-zh_CN-huayan-medium"
        const val KO_VITS = "models/vits-mimic3-ko_KO-kss_low"

        // STT Model paths - Keep as-is
        const val WHISPER_TINY_EN = "models/sherpa-onnx-whisper-base"
    }

    // TTS Speed settings - Keep as-is
    const val TTS_SPEED = 0.8f

    // ✅ NEW: ML Kit Translation - Track downloaded languages (use SharedPrefs keys)
    object Translation {
        val SOURCE_LANGUAGES = listOf("es", "fr", "zh", "ko")  // Non-English sources → en
        const val PREF_DOWNLOADED_LANGS = "mlkit_downloaded_langs"  // Comma-separated list
        const val TOTAL_MODELS = 4 // 4 models
    }
}