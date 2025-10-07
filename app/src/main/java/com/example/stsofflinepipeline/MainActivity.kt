package com.example.stsofflinepipeline

import com.google.mlkit.nl.translate.TranslateLanguage
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.io.File
import android.util.Log
import androidx.appcompat.app.AlertDialog
import com.example.sts_offline_pipeline.AudioRecorder
import com.example.sts_offline_pipeline.R
import com.example.sts_offline_pipeline.STTService
import com.example.sts_offline_pipeline.TTSService

class MainActivity : AppCompatActivity() {

    // UI Components
    private lateinit var inputText: TextInputEditText
    private lateinit var languageSpinner: Spinner
    private lateinit var generateButton: Button
    private lateinit var playButton: Button
    private lateinit var recordButton: Button  // New
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var detectedLanguageText: TextView
    private var translatedText: String = ""
    private lateinit var translateButton: Button

    // Services
    private lateinit var ttsService: TTSService
    private lateinit var sttService: STTService  // New
    private lateinit var translationService: TranslationService

    // Audio
    private var currentAudioFile: File? = null
    private val audioRecorder = AudioRecorder()  // New

    // State
    private var permissionsGranted = false

    // Constants
    private val PERMISSION_REQUEST_CODE = 100
    private val REQUIRED_PERMISSIONS = arrayOf(
        Manifest.permission.RECORD_AUDIO
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initializeViews()
        setupLanguageSpinner()
        setupButtonListeners()

        // Initialize services
        ttsService = TTSService(this)
        sttService = STTService(this)  // New
        translationService = TranslationService()

        checkAndRequestPermissions()
    }

    private fun initializeViews() {
        inputText = findViewById(R.id.inputText)
        languageSpinner = findViewById(R.id.languageSpinner)
        generateButton = findViewById(R.id.generateButton)
        playButton = findViewById(R.id.playButton)
        recordButton = findViewById(R.id.recordButton)  // New
        statusText = findViewById(R.id.statusText)
        progressBar = findViewById(R.id.progressBar)
        detectedLanguageText = findViewById(R.id.detectedLanguageText)
        translateButton = findViewById(R.id.translateButton)

        // Disable buttons until permissions are granted
        generateButton.isEnabled = false
        playButton.isEnabled = false
        recordButton.isEnabled = false  // New
        translateButton.isEnabled = false
    }

    private fun setupLanguageSpinner() {
        val languages = arrayOf(
            "English",
            "Spanish",
            "French",
            "Chinese",
            "Korean"
        )

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            languages
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        languageSpinner.adapter = adapter
    }

    private fun getSelectedLanguageCode(): String {
        return when (languageSpinner.selectedItemPosition) {
            0 -> "en"
            1 -> "es"
            2 -> "fr"
            3 -> "zh"
            4 -> "ko"
            else -> "en"
        }
    }

    private fun getSpinnerIndexForLanguage(code: String): Int {
        return when (code.lowercase()) {
            "en" -> 0
            "es" -> 1
            "fr" -> 2
            "zh" -> 3
            "ko" -> 4
            else -> 0  // default to English if not in spinner
        }
    }

    private fun checkAndRequestPermissions() {
        val permissionsNeeded = REQUIRED_PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (permissionsNeeded.isEmpty()) {
            onPermissionsGranted()
        } else {
            updateStatus("Please grant microphone permission to continue...")
            ActivityCompat.requestPermissions(
                this,
                permissionsNeeded.toTypedArray(),
                PERMISSION_REQUEST_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == PERMISSION_REQUEST_CODE) {
            val allGranted = grantResults.isNotEmpty() &&
                    grantResults.all { it == PackageManager.PERMISSION_GRANTED }

            if (allGranted) {
                permissionsGranted = true
                onPermissionsGranted()
            } else {
                updateStatus("Microphone permission denied")
                Toast.makeText(
                    this,
                    "Microphone permission is required for speech recognition",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun onPermissionsGranted() {
        updateStatus("Permissions granted. Initializing models...")
        permissionsGranted = true
        initializeModels()
    }

    private fun setupButtonListeners() {
        generateButton.setOnClickListener {
            if (permissionsGranted) {
                generateSpeech()
            }
        }

        playButton.setOnClickListener {
            if (permissionsGranted) {
                playAudio()
            }
        }

        // New: Record button listener
        recordButton.setOnClickListener {
            if (permissionsGranted) {
                toggleRecording()
            }
        }

        translateButton.setOnClickListener {
            translateCurrentText()
        }
    }

    private fun initializeModels() {
        if (!permissionsGranted) {
            updateStatus("Waiting for permissions...")
            return
        }

        updateStatus("Initializing TTS and STT models...")
        showProgress(true)
        setButtonsEnabled(false)

        lifecycleScope.launch {
            try {
                // Initialize TTS
                ttsService.initialize()
                Log.d("MainActivity", "TTS initialized")

                // Initialize STT
                sttService.initialize()
                Log.d("MainActivity", "STT initialized")

                updateStatus("Models initialized! Translation models will download in background...")

                // ✅ Download translation models in BACKGROUND (non-blocking)
                launch {
                    try {
                        val langs = listOf("es", "fr", "zh", "ko")
                        langs.forEach { lang ->
                            translationService.downloadModels(lang, TranslateLanguage.ENGLISH)
                            Log.d("MainActivity", "Downloaded translation model for $lang")
                        }
                        Log.d("MainActivity", "All translation models ready")
                        runOnUiThread {
                            Toast.makeText(
                                this@MainActivity,
                                "Translation models downloaded",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Translation model download error: ${e.message}")
                    }
                }

                // ✅ Enable buttons immediately after TTS/STT init
                updateStatus("Ready! (Translation models downloading...)")
                showProgress(false)
                generateButton.isEnabled = true
                recordButton.isEnabled = true

                inputText.setText("Hello, this is a text to speech demonstration.")

            } catch (e: Exception) {
                updateStatus("Error initializing models: ${e.message}")
                showProgress(false)
                Toast.makeText(
                    this@MainActivity,
                    "Failed to initialize: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // New: Toggle recording
    private fun toggleRecording() {
        if (audioRecorder.isRecording()) {
            stopRecordingAndTranscribe()
        } else {
            startRecording()
        }
    }

    // New: Start recording
    private fun startRecording() {
        updateStatus("Recording... Tap again to stop")
        recordButton.text = "Stop Recording"
        recordButton.setBackgroundColor(getColor(android.R.color.holo_red_dark))

        generateButton.isEnabled = false
        playButton.isEnabled = false

        audioRecorder.startRecording()
    }

    // New: Stop recording and transcribe
    private fun stopRecordingAndTranscribe() {
        val audioData = audioRecorder.stopRecording()

        recordButton.text = "Start Recording"
        recordButton.setBackgroundColor(getColor(android.R.color.holo_blue_dark))

        updateStatus("Transcribing...")
        showProgress(true)

        lifecycleScope.launch {
            try {
                val result = sttService.transcribe(audioData)

                if (result.text.isNotEmpty()) {
                    inputText.setText(result.text)

                    val languageName = getLanguageName(result.language)
                    detectedLanguageText.text = "Detected: $languageName"

                    // NEW: Update TTS spinner
                    val spinnerIndex = getSpinnerIndexForLanguage(result.language)
                    languageSpinner.setSelection(spinnerIndex)

                    // Enable translate button if not English
                    if (result.language != "en") {
                        translateButton.isEnabled = true
                    }

                    updateStatus("Transcription complete!")
                    Toast.makeText(
                        this@MainActivity,
                        "Detected $languageName",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    updateStatus("No speech detected")
                    detectedLanguageText.text = "Detected: -"
                }

            } catch (e: Exception) {
                updateStatus("Transcription error: ${e.message}")
                detectedLanguageText.text = "Detected: Error"
            } finally {
                showProgress(false)
                generateButton.isEnabled = true
            }
        }
    }

    private fun getLanguageName(code: String): String {
        return when (code.lowercase()) {
            "en" -> "English"
            "es" -> "Spanish"
            "fr" -> "French"
            "zh" -> "Chinese"
            "ja" -> "Japanese"
            "ko" -> "Korean"
            "de" -> "German"
            "it" -> "Italian"
            "pt" -> "Portuguese"
            "ru" -> "Russian"
            "ar" -> "Arabic"
            "hi" -> "Hindi"
            else -> code.uppercase()
        }
    }

    private fun generateSpeech() {
        val text = inputText.text.toString().trim()

        if (text.isEmpty()) {
            Toast.makeText(this, "Please enter some text", Toast.LENGTH_SHORT).show()
            return
        }

        val language = getSelectedLanguageCode()
        val languageName = languageSpinner.selectedItem.toString()

        updateStatus("Generating $languageName speech...")
        showProgress(true)
        setButtonsEnabled(false)
        playButton.isEnabled = false

        lifecycleScope.launch {
            try {
                val outputDir = File(filesDir, "audio_output")
                if (!outputDir.exists()) {
                    outputDir.mkdirs()
                }

                val outputFile = File(outputDir, "tts_${System.currentTimeMillis()}.wav")

                val audioFile = ttsService.generateSpeech(
                    text = text,
                    language = language,
                    outputFile = outputFile
                )

                if (audioFile != null && audioFile.exists()) {
                    currentAudioFile = audioFile
                    updateStatus("Speech generated successfully!")
                    playButton.isEnabled = true

                    Toast.makeText(
                        this@MainActivity,
                        "Audio generated!",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    updateStatus("Failed to generate speech")
                }

            } catch (e: Exception) {
                updateStatus("Error: ${e.message}")
                Toast.makeText(
                    this@MainActivity,
                    "Error: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                showProgress(false)
                setButtonsEnabled(true)
            }
        }
    }

    private fun translateCurrentText() {
        val text = inputText.text.toString().trim()

        if (text.isEmpty()) {
            Toast.makeText(this, "No text to translate", Toast.LENGTH_SHORT).show()
            return
        }

        val language = getSelectedLanguageCode()

        if (language == "en") {
            Toast.makeText(this, "Text is already in English", Toast.LENGTH_SHORT).show()
            return
        }

        updateStatus("Translating to English...")
        showProgress(true)
        translateButton.isEnabled = false
        generateButton.isEnabled = false

        lifecycleScope.launch {
            try {
                val translated = translationService.translateToEnglish(text, language)

                if (translated.isNotEmpty() && translated != text) {
                    translatedText = translated

                    // Show translation in a dialog or update UI
                    showTranslationDialog(text, translated)

                    updateStatus("Translation complete!")

                    // Optionally generate English TTS for translation
                    // You can add a checkbox to auto-generate

                } else {
                    updateStatus("Translation failed")
                    Toast.makeText(
                        this@MainActivity,
                        "Translation failed. Check if Ollama is running.",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } catch (e: Exception) {
                updateStatus("Translation error: ${e.message}")
                Toast.makeText(
                    this@MainActivity,
                    "Translation error",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                showProgress(false)
                translateButton.isEnabled = true
                generateButton.isEnabled = true
            }
        }
    }

    private fun showTranslationDialog(original: String, translated: String) {
        val dialog = AlertDialog.Builder(this)
            .setTitle("Translation")
            .setMessage("Original (${getSelectedLanguageCode()}):\n$original\n\nEnglish:\n$translated")
            .setPositiveButton("Use Translation") { _, _ ->
                // Replace text with translation
                inputText.setText(translated)
                // Switch to English in spinner
                languageSpinner.setSelection(0) // 0 = English
                Toast.makeText(this, "Switched to English", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Keep Original") { dialog, _ ->
                dialog.dismiss()
            }
            .setNeutralButton("Generate Both") { _, _ ->
                // Generate TTS for both languages
                generateBothLanguages(original, translated)
            }
            .create()

        dialog.show()
    }

    private fun generateBothLanguages(original: String, translated: String) {
        updateStatus("Generating speech for both languages...")
        showProgress(true)

        lifecycleScope.launch {
            try {
                val originalLang = getSelectedLanguageCode()

                // Generate original language TTS
                val outputDir = File(filesDir, "audio_output")
                if (!outputDir.exists()) {
                    outputDir.mkdirs()
                }

                val originalFile = File(outputDir, "original_${System.currentTimeMillis()}.wav")
                ttsService.generateSpeech(original, originalLang, originalFile)

                // Generate English translation TTS
                val translatedFile = File(outputDir, "translated_${System.currentTimeMillis()}.wav")
                ttsService.generateSpeech(translated, "en", translatedFile)

                updateStatus("Generated speech for both versions!")
                Toast.makeText(
                    this@MainActivity,
                    "Generated audio in both languages",
                    Toast.LENGTH_SHORT
                ).show()

            } catch (e: Exception) {
                updateStatus("Error: ${e.message}")
            } finally {
                showProgress(false)
            }
        }
    }

    private fun playAudio() {
        val audioFile = currentAudioFile

        if (audioFile == null || !audioFile.exists()) {
            Toast.makeText(this, "No audio file to play", Toast.LENGTH_SHORT).show()
            return
        }

        updateStatus("Playing audio...")
        setButtonsEnabled(false)
        showProgress(true)

        lifecycleScope.launch {
            try {
                val text = inputText.text.toString().trim()
                val language = getSelectedLanguageCode()

                ttsService.generateAndPlaySpeech(text, language)

                updateStatus("Playback complete")

            } catch (e: Exception) {
                updateStatus("Error playing audio: ${e.message}")
            } finally {
                showProgress(false)
                setButtonsEnabled(true)
                playButton.isEnabled = true
            }
        }
    }

    private fun updateStatus(message: String) {
        runOnUiThread {
            statusText.text = message
        }
    }

    private fun showProgress(show: Boolean) {
        runOnUiThread {
            progressBar.visibility = if (show) View.VISIBLE else View.GONE
        }
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        runOnUiThread {
            if (permissionsGranted) {
                generateButton.isEnabled = enabled
                recordButton.isEnabled = enabled
            }
            inputText.isEnabled = enabled
            languageSpinner.isEnabled = enabled
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (audioRecorder.isRecording()) {
            audioRecorder.stopRecording()
        }
        ttsService.release()
        sttService.release()
    }
}