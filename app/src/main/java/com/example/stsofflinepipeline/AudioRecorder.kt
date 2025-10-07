package com.example.sts_offline_pipeline

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log

class AudioRecorder {

    companion object {
        private const val TAG = "AudioRecorder"
        private const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private val recordedData = mutableListOf<Short>()

    fun startRecording() {
        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT
        )

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            bufferSize
        )

        recordedData.clear()
        isRecording = true

        audioRecord?.startRecording()
        Log.d(TAG, "Recording started")

        // Start reading in background thread
        Thread {
            val buffer = ShortArray(bufferSize)
            while (isRecording) {
                val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                if (read > 0) {
                    synchronized(recordedData) {
                        recordedData.addAll(buffer.take(read))
                    }
                }
            }
        }.start()
    }

    fun stopRecording(): FloatArray {
        isRecording = false
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null

        Log.d(TAG, "Recording stopped, samples: ${recordedData.size}")

        // Convert Short array to Float array normalized to [-1, 1]
        val floatData = synchronized(recordedData) {
            recordedData.map { it.toFloat() / Short.MAX_VALUE }.toFloatArray()
        }

        recordedData.clear()
        return floatData
    }

    fun isRecording(): Boolean = isRecording
}