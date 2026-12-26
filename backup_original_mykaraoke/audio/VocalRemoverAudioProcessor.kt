package com.mykaraoke.app.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Real-time stereo center-channel cancellation processor (L - R balanced dual-mono PCM).
 * Keeps audio graph active for stereo 16-bit PCM so toggling Vocal Cut ON/OFF is glitch-free.
 */
@UnstableApi
class VocalRemoverAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var vocalCutEnabled: Boolean = false

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun isActive(): Boolean {
        return inputAudioFormat != AudioFormat.NOT_SET
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)

        if (vocalCutEnabled && inputAudioFormat.channelCount == 2) {
            while (inputBuffer.remaining() >= 4) {
                val left = inputBuffer.short.toInt()
                val right = inputBuffer.short.toInt()
                // Center-channel cancellation: (L - R) / 2 written as balanced dual-mono PCM
                val diff = ((left - right) / 2).coerceIn(-32768, 32767).toShort()
                outputBuffer.putShort(diff)
                outputBuffer.putShort(diff)
            }
            while (inputBuffer.hasRemaining()) {
                outputBuffer.put(inputBuffer.get())
            }
        } else {
            outputBuffer.put(inputBuffer)
        }

        outputBuffer.flip()
    }
}
