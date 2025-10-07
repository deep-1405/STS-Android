package com.example.sts_offline_pipeline

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.k2fsa.sherpa.onnx.GeneratedAudio
import java.io.File
import java.io.FileOutputStream

object AudioUtils {

    private const val TAG = "AudioUtils"

    // Save generated audio to WAV file
    fun saveToWavFile(audio: GeneratedAudio, outputFile: File) {
        val samples = audio.samples
        val sampleRate = audio.sampleRate

        try {
            FileOutputStream(outputFile).use { fos ->
                // Write WAV header
                writeWavHeader(fos, samples.size, sampleRate)

                // Convert float samples to 16-bit PCM
                val pcmData = floatArrayToPcm16(samples)
                fos.write(pcmData)
            }
            Log.d(TAG, "Audio saved to: ${outputFile.absolutePath}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving audio file", e)
        }
    }

    // Play audio using AudioTrack
    fun playAudio(audio: GeneratedAudio) {
        val samples = audio.samples
        val sampleRate = audio.sampleRate

        try {
            val audioFormat = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val bufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            // Convert float to 16-bit PCM
            val pcmData = floatArrayToPcm16(samples)

            audioTrack.play()
            audioTrack.write(pcmData, 0, pcmData.size)

            // Wait for playback to finish
            Thread.sleep(((samples.size.toFloat() / sampleRate) * 1000).toLong())

            audioTrack.stop()
            audioTrack.release()

            Log.d(TAG, "Audio playback complete")
        } catch (e: Exception) {
            Log.e(TAG, "Error playing audio", e)
        }
    }

    // Convert float array to 16-bit PCM byte array
    private fun floatArrayToPcm16(floatArray: FloatArray): ByteArray {
        val pcmData = ByteArray(floatArray.size * 2)
        var index = 0

        for (sample in floatArray) {
            val clampedSample = sample.coerceIn(-1.0f, 1.0f)
            val pcmSample = (clampedSample * 32767).toInt().toShort()

            // Little-endian byte order
            pcmData[index++] = (pcmSample.toInt() and 0xFF).toByte()
            pcmData[index++] = ((pcmSample.toInt() shr 8) and 0xFF).toByte()
        }

        return pcmData
    }

    // Write WAV file header
    private fun writeWavHeader(fos: FileOutputStream, dataSize: Int, sampleRate: Int) {
        val byteRate = sampleRate * 2
        val dataChunkSize = dataSize * 2
        val fileSize = dataChunkSize + 36

        // RIFF chunk
        fos.write("RIFF".toByteArray())
        fos.write(intToByteArray(fileSize))
        fos.write("WAVE".toByteArray())

        // fmt chunk
        fos.write("fmt ".toByteArray())
        fos.write(intToByteArray(16))
        fos.write(shortToByteArray(1))
        fos.write(shortToByteArray(1))
        fos.write(intToByteArray(sampleRate))
        fos.write(intToByteArray(byteRate))
        fos.write(shortToByteArray(2))
        fos.write(shortToByteArray(16))

        // data chunk
        fos.write("data".toByteArray())
        fos.write(intToByteArray(dataChunkSize))
    }

    private fun intToByteArray(value: Int): ByteArray {
        return byteArrayOf(
            (value and 0xFF).toByte(),
            ((value shr 8) and 0xFF).toByte(),
            ((value shr 16) and 0xFF).toByte(),
            ((value shr 24) and 0xFF).toByte()
        )
    }

    private fun shortToByteArray(value: Int): ByteArray {
        return byteArrayOf(
            (value and 0xFF).toByte(),
            ((value shr 8) and 0xFF).toByte()
        )
    }
}