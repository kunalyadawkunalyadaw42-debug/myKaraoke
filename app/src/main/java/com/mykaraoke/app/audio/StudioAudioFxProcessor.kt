package com.mykaraoke.app.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight real-time stereo PCM processor for myKaraoke Play Mixer:
 * - Bass Boost: 1-pole low-pass shelf filter (low CPU/RAM, safe on Android 8.1 / 2GB RAM)
 * - 8D Spatial Audio: smooth stereo L <-> R panning LFO
 */
@UnstableApi
class StudioAudioFxProcessor : BaseAudioProcessor() {

    @Volatile
    var bassBoostAmount: Float = 0f // 0f..1f

    @Volatile
    var spatial8dEnabled: Boolean = false

    private var lpLeft = 0f
    private var lpRight = 0f
    private var panPhase = 0.0

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        lpLeft = 0f
        lpRight = 0f
    }

    override fun isActive(): Boolean = inputAudioFormat != AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val bass = bassBoostAmount.coerceIn(0f, 1f)
        val use8d = spatial8dEnabled
        val isStereo = inputAudioFormat.channelCount == 2

        if (!isStereo || (bass < 0.01f && !use8d)) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000).toDouble()
        // Smooth low-pass alpha for ~160 Hz bass shelf
        val alpha = 0.025f
        val phaseStep = (2.0 * PI * 0.14) / sampleRate // ~7s full L-R sweep

        while (inputBuffer.remaining() >= 4) {
            var left = inputBuffer.short.toFloat()
            var right = inputBuffer.short.toFloat()

            if (bass >= 0.01f) {
                lpLeft += alpha * (left - lpLeft)
                lpRight += alpha * (right - lpRight)
                val boostGain = bass * 1.15f
                left += lpLeft * boostGain
                right += lpRight * boostGain
            }

            if (use8d) {
                val pan = sin(panPhase).toFloat() // -1..+1
                val leftGain = 0.58f + 0.42f * (-pan)
                val rightGain = 0.58f + 0.42f * pan
                left *= leftGain
                right *= rightGain
                panPhase += phaseStep
                if (panPhase >= 2.0 * PI) panPhase -= 2.0 * PI
            }

            outputBuffer.putShort(left.toInt().coerceIn(-32768, 32767).toShort())
            outputBuffer.putShort(right.toInt().coerceIn(-32768, 32767).toShort())
        }

        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
        outputBuffer.flip()
    }
}
