package com.mykaraoke.app.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/**
 * Lightweight circular PCM ring buffer (mono 44.1 kHz, 16-bit) used to pass
 * post-processed music PCM from Media3 TeeAudioProcessor to the real-time karaoke mixer.
 */
class PcmRingBuffer(
    private val capacitySamples: Int = TARGET_SAMPLE_RATE * 2 // 2 seconds (~176 KB)
) {
    private val buffer = ShortArray(capacitySamples)
    private var readPos = 0
    private var writePos = 0
    private var available = 0
    private val lock = Any()

    @Volatile
    var isCapturing: Boolean = false

    fun clear() {
        synchronized(lock) {
            readPos = 0
            writePos = 0
            available = 0
        }
    }

    fun writeStereoOrMonoPcm(
        source: ByteBuffer,
        sampleRateHz: Int,
        channelCount: Int
    ) {
        if (!isCapturing || sampleRateHz <= 0 || channelCount <= 0) return

        val dup = source.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN)
        val totalShorts = dup.remaining() / 2
        val frameCount = totalShorts / channelCount
        if (frameCount <= 0) return

        // Convert incoming frames to mono shorts
        val monoInput = ShortArray(frameCount)
        if (channelCount == 1) {
            for (i in 0 until frameCount) {
                monoInput[i] = dup.short
            }
        } else {
            for (i in 0 until frameCount) {
                var sum = 0
                for (ch in 0 until channelCount) {
                    sum += dup.short.toInt()
                }
                monoInput[i] = (sum / channelCount).toShort()
            }
        }

        val resampled = if (sampleRateHz == TARGET_SAMPLE_RATE) {
            monoInput
        } else {
            resampleLinear(monoInput, sampleRateHz, TARGET_SAMPLE_RATE)
        }

        synchronized(lock) {
            val maxBacklog = TARGET_SAMPLE_RATE / 4 // cap latency drift at 250ms
            for (sample in resampled) {
                if (available >= capacitySamples) {
                    readPos = (readPos + 1) % capacitySamples
                    available--
                }
                buffer[writePos] = sample
                writePos = (writePos + 1) % capacitySamples
                available++
            }
            if (available > maxBacklog) {
                val drop = available - maxBacklog
                readPos = (readPos + drop) % capacitySamples
                available -= drop
            }
        }
    }

    fun readInto(dest: ShortArray, count: Int): Int {
        synchronized(lock) {
            val toRead = min(count, available)
            for (i in 0 until toRead) {
                dest[i] = buffer[readPos]
                readPos = (readPos + 1) % capacitySamples
            }
            available -= toRead
            if (toRead < count) {
                for (i in toRead until count) {
                    dest[i] = 0
                }
            }
            return toRead
        }
    }

    private fun resampleLinear(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = ((input.size / ratio).toInt()).coerceAtLeast(1)
        val output = ShortArray(outLen)
        val lastIdx = input.lastIndex
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, lastIdx)
            val idx1 = (idx0 + 1).coerceAtMost(lastIdx)
            val frac = srcPos - idx0
            val s0 = input[idx0].toDouble()
            val s1 = input[idx1].toDouble()
            output[i] = (s0 + (s1 - s0) * frac).toInt().coerceIn(-32768, 32767).toShort()
        }
        return output
    }

    companion object {
        const val TARGET_SAMPLE_RATE = 44100
    }
}
