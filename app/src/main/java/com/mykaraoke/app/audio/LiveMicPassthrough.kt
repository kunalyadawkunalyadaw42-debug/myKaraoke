package com.mykaraoke.app.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Process
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

/**
 * Direct real-time microphone-to-speaker/headphone live pass-through (NO recording, NO file saved).
 * Uses a low-latency AudioRecord -> AudioTrack loop with adjustable mic gain and soft limiting.
 */
class LiveMicPassthrough {

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _micGain = MutableStateFlow(1.3f)
    val micGain: StateFlow<Float> = _micGain.asStateFlow()

    @Volatile
    private var stopRequested = false
    private var workerThread: Thread? = null

    fun setMicGain(gain: Float) {
        _micGain.value = gain.coerceIn(0.2f, 3.0f)
    }

    @SuppressLint("MissingPermission")
    fun start(onError: (String) -> Unit = {}) {
        if (_isActive.value) return
        stopRequested = false

        workerThread = Thread({
            var audioRecord: AudioRecord? = null
            var audioTrack: AudioTrack? = null
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

                val minRecBytes = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                val minPlayBytes = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                val chunkBytes = max(minRecBytes, 1024)
                val chunkSamples = chunkBytes / 2

                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRecBytes * 2
                )
                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("Microphone failed to initialize.")
                }

                val trackBuilder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minPlayBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    trackBuilder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                }
                audioTrack = trackBuilder.build()

                audioRecord.startRecording()
                audioTrack.play()
                _isActive.value = true
                Log.d(TAG, "Live mic pass-through started")

                val pcm = ShortArray(chunkSamples)
                while (!stopRequested) {
                    val read = audioRecord.read(pcm, 0, chunkSamples)
                    if (read <= 0) continue

                    val gain = _micGain.value
                    if (gain != 1.0f) {
                        for (i in 0 until read) {
                            val boosted = (pcm[i].toFloat() * gain).coerceIn(-32768f, 32767f)
                            pcm[i] = boosted.toInt().toShort()
                        }
                    }
                    audioTrack.write(pcm, 0, read, AudioTrack.WRITE_BLOCKING)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Live mic failed: ${e.message}", e)
                onError(e.message ?: "Live mic unavailable")
            } finally {
                _isActive.value = false
                try {
                    audioRecord?.stop()
                    audioRecord?.release()
                } catch (_: Exception) {
                }
                try {
                    audioTrack?.stop()
                    audioTrack?.release()
                } catch (_: Exception) {
                }
                Log.d(TAG, "Live mic pass-through stopped")
            }
        }, "LiveMicPassthroughThread")
        workerThread?.start()
    }

    fun stop() {
        stopRequested = true
        try {
            workerThread?.join(800L)
        } catch (_: InterruptedException) {
        }
        workerThread = null
        _isActive.value = false
    }

    companion object {
        private const val TAG = "LiveMicPassthrough"
        const val SAMPLE_RATE = 44100
    }
}
