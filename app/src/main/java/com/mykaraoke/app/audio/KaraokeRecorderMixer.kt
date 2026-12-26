package com.mykaraoke.app.audio

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class RecordingResult(
    val displayName: String,
    val uri: Uri?,
    val filePath: String?
)

/**
 * Records 44.1 kHz Mono PCM from AudioRecord, applies mic gain & circular-buffer echo,
 * optionally mixes live music PCM (post-VocalCut/Pitch/Speed), and encodes directly
 * into an AAC .m4a file in Music/MyKaraoke/ via MediaCodec + MediaMuxer.
 */
class KaraokeRecorderMixer(private val context: Context) {

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _micGain = MutableStateFlow(1.2f)
    val micGain: StateFlow<Float> = _micGain.asStateFlow()

    private val _echoAmount = MutableStateFlow(0.25f)
    val echoAmount: StateFlow<Float> = _echoAmount.asStateFlow()

    private val _liveMonitorEnabled = MutableStateFlow(false)
    val liveMonitorEnabled: StateFlow<Boolean> = _liveMonitorEnabled.asStateFlow()

    @Volatile
    private var stopRequested = false

    private var workerThread: Thread? = null

    fun setMicGain(gain: Float) {
        _micGain.value = gain.coerceIn(0f, 3f)
    }

    fun setEchoAmount(echo: Float) {
        _echoAmount.value = echo.coerceIn(0f, 1f)
    }

    fun setLiveMonitorEnabled(enabled: Boolean) {
        _liveMonitorEnabled.value = enabled
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        titleHint: String,
        musicTapBuffer: PcmRingBuffer?,
        musicVolumeProvider: () -> Float,
        onFinished: (Result<RecordingResult>) -> Unit
    ) {
        if (_isRecording.value) return
        stopRequested = false
        _recordingDurationMs.value = 0L

        val safeTitle = titleHint
            .replace(Regex("[^A-Za-z0-9_\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(36)
            .ifBlank { "Track" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Karaoke_${safeTitle}_$stamp.m4a"

        musicTapBuffer?.clear()
        musicTapBuffer?.isCapturing = true

        workerThread = Thread({
            var audioRecord: AudioRecord? = null
            var monitorTrack: AudioTrack? = null
            var codec: MediaCodec? = null
            var muxer: MediaMuxer? = null
            var muxerStarted = false
            var pfd: ParcelFileDescriptor? = null
            var pendingUri: Uri? = null
            var legacyFile: File? = null

            try {
                val minRecBytes = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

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

                // Optional low-latency monitor AudioTrack (only opened when Live Monitor is enabled)
                if (_liveMonitorEnabled.value) {
                    try {
                        val minTrackBytes = AudioTrack.getMinBufferSize(
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT
                        ).coerceAtLeast(2048)
                        val trackBuilder = AudioTrack.Builder()
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            .setAudioFormat(
                                AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(SAMPLE_RATE)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build()
                            )
                            .setBufferSizeInBytes(minTrackBytes)
                            .setTransferMode(AudioTrack.MODE_STREAM)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            trackBuilder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                        }
                        monitorTrack = trackBuilder.build()
                        monitorTrack.play()
                    } catch (e: Exception) {
                        Log.w("KaraokeRecorderMixer", "Monitor AudioTrack unavailable: ${e.message}")
                        monitorTrack = null
                    }
                }

                // Configure MediaCodec AAC encoder
                val aacFormat = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    SAMPLE_RATE,
                    1
                ).apply {
                    setInteger(
                        MediaFormat.KEY_AAC_PROFILE,
                        MediaCodecInfo.CodecProfileLevel.AACObjectLC
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
                }

                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                codec.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                codec.start()

                // Create output destination in Music/MyKaraoke/
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Audio.Media.TITLE, fileName.removeSuffix(".m4a"))
                        put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                        put(
                            MediaStore.Audio.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_MUSIC}/MyKaraoke"
                        )
                        put(MediaStore.Audio.Media.IS_MUSIC, 1)
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: throw IllegalStateException("Failed to create MediaStore recording entry.")
                    pendingUri = uri
                    pfd = context.contentResolver.openFileDescriptor(uri, "rw")
                        ?: throw IllegalStateException("Failed to open output file descriptor.")
                    muxer = MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                } else {
                    @Suppress("DEPRECATION")
                    val musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                    val outDir = File(musicDir, "MyKaraoke")
                    if (!outDir.exists()) outDir.mkdirs()
                    val file = File(outDir, fileName)
                    legacyFile = file
                    muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                }

                audioRecord.startRecording()
                _isRecording.value = true
                Log.d("KaraokeRecorderMixer", "Recording started: $fileName")

                val readSamplesCount = max(1024, minRecBytes / 2)
                val micShorts = ShortArray(readSamplesCount)
                val musicShorts = ShortArray(readSamplesCount)
                val mixedShorts = ShortArray(readSamplesCount)
                val monitorShorts = ShortArray(readSamplesCount)

                // ~140ms circular delay buffer for smooth studio vocal echo
                val delaySamples = (SAMPLE_RATE * 0.14).toInt()
                val echoBuffer = ShortArray(delaySamples)
                var delayIndex = 0

                var trackIndex = -1
                var totalEncodedSamples = 0L
                val bufferInfo = MediaCodec.BufferInfo()
                val pcmByteBuffer = ByteBuffer.allocate(readSamplesCount * 2)
                    .order(ByteOrder.LITTLE_ENDIAN)

                while (!stopRequested) {
                    val samplesRead = audioRecord.read(micShorts, 0, readSamplesCount)
                    if (samplesRead <= 0) continue

                    val gain = _micGain.value
                    val echo = _echoAmount.value
                    val musicVol = musicVolumeProvider().coerceIn(0f, 1f)
                    val hasMusic = musicTapBuffer != null

                    if (musicTapBuffer != null) {
                        musicTapBuffer.readInto(musicShorts, samplesRead)
                    }

                    for (i in 0 until samplesRead) {
                        var voice = micShorts[i].toFloat() * gain

                        if (echo > 0.01f) {
                            val delayed = echoBuffer[delayIndex].toFloat()
                            val wet = voice + delayed * echo * 0.48f
                            val feedback = voice + delayed * echo * 0.30f
                            echoBuffer[delayIndex] = feedback.coerceIn(-32768f, 32767f).toInt().toShort()
                            delayIndex = (delayIndex + 1) % delaySamples
                            voice = wet
                        }

                        val voiceSample = voice.coerceIn(-32768f, 32767f)
                        monitorShorts[i] = voiceSample.toInt().toShort()

                        val combined = if (hasMusic) {
                            voiceSample + (musicShorts[i].toFloat() * musicVol)
                        } else {
                            voiceSample
                        }
                        mixedShorts[i] = combined.coerceIn(-32768f, 32767f).toInt().toShort()
                    }

                    if (_liveMonitorEnabled.value) {
                        monitorTrack?.write(monitorShorts, 0, samplesRead, AudioTrack.WRITE_NON_BLOCKING)
                    }

                    pcmByteBuffer.clear()
                    for (i in 0 until samplesRead) {
                        pcmByteBuffer.putShort(mixedShorts[i])
                    }
                    pcmByteBuffer.flip()

                    // Feed PCM bytes to MediaCodec in chunks that fit codec input buffer
                    while (pcmByteBuffer.hasRemaining()) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx) ?: break
                            inBuf.clear()
                            val chunkSize = minOf(inBuf.remaining(), pcmByteBuffer.remaining())
                            val oldLimit = pcmByteBuffer.limit()
                            pcmByteBuffer.limit(pcmByteBuffer.position() + chunkSize)
                            inBuf.put(pcmByteBuffer)
                            pcmByteBuffer.limit(oldLimit)

                            val ptsUs = (totalEncodedSamples * 1_000_000L) / SAMPLE_RATE
                            totalEncodedSamples += (chunkSize / 2)
                            codec.queueInputBuffer(inIdx, 0, chunkSize, ptsUs, 0)
                        } else {
                            break
                        }
                    }

                    _recordingDurationMs.value = (totalEncodedSamples * 1000L) / SAMPLE_RATE

                    val result = drainEncoder(codec, muxer, bufferInfo, trackIndex, muxerStarted)
                    trackIndex = result.first
                    muxerStarted = result.second
                }

                // Signal End-Of-Stream so MediaCodec flushes remaining AAC frames cleanly
                val eosIdx = codec.dequeueInputBuffer(10_000L)
                if (eosIdx >= 0) {
                    val ptsUs = (totalEncodedSamples * 1_000_000L) / SAMPLE_RATE
                    codec.queueInputBuffer(
                        eosIdx,
                        0,
                        0,
                        ptsUs,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                    )
                }

                var eosReached = false
                var drainAttempts = 0
                while (!eosReached && drainAttempts < 40) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(codec.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0 &&
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                                muxerStarted
                            ) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                            }
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                eosReached = true
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                        }
                        else -> drainAttempts++
                    }
                }

                if (muxerStarted) {
                    muxer.stop()
                }
                muxer.release()
                muxer = null

                pfd?.close()
                pfd = null

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pendingUri != null) {
                    val publish = ContentValues().apply {
                        put(MediaStore.Audio.Media.IS_PENDING, 0)
                    }
                    context.contentResolver.update(pendingUri, publish, null, null)
                } else if (legacyFile != null) {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(legacyFile.absolutePath),
                        arrayOf("audio/mp4"),
                        null
                    )
                }

                onFinished(
                    Result.success(
                        RecordingResult(
                            displayName = fileName,
                            uri = pendingUri,
                            filePath = legacyFile?.absolutePath
                        )
                    )
                )
            } catch (e: Exception) {
                Log.e("KaraokeRecorderMixer", "Recording failed: ${e.message}", e)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pendingUri != null) {
                        context.contentResolver.delete(pendingUri, null, null)
                    } else {
                        legacyFile?.delete()
                    }
                } catch (_: Exception) {
                }
                onFinished(Result.failure(e))
            } finally {
                musicTapBuffer?.isCapturing = false
                _isRecording.value = false
                try {
                    audioRecord?.stop()
                    audioRecord?.release()
                } catch (_: Exception) {
                }
                try {
                    monitorTrack?.stop()
                    monitorTrack?.release()
                } catch (_: Exception) {
                }
                try {
                    codec?.stop()
                    codec?.release()
                } catch (_: Exception) {
                }
                try {
                    if (muxerStarted) muxer?.stop()
                    muxer?.release()
                } catch (_: Exception) {
                }
                try {
                    pfd?.close()
                } catch (_: Exception) {
                }
            }
        }, "KaraokeRecorderMixerThread")
        workerThread?.start()
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        currentTrackIndex: Int,
        currentlyStarted: Boolean
    ): Pair<Int, Boolean> {
        var trackIdx = currentTrackIndex
        var started = currentlyStarted
        while (true) {
            val outIdx = codec.dequeueOutputBuffer(bufferInfo, 0L)
            if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!started) {
                    trackIdx = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    started = true
                }
            } else if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)
                if (outBuf != null && bufferInfo.size > 0 &&
                    (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                    started
                ) {
                    outBuf.position(bufferInfo.offset)
                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                    muxer.writeSampleData(trackIdx, outBuf, bufferInfo)
                }
                codec.releaseOutputBuffer(outIdx, false)
            }
        }
        return trackIdx to started
    }

    fun stopRecording() {
        stopRequested = true
        try {
            workerThread?.join(2000L)
        } catch (_: InterruptedException) {
        }
        workerThread = null
    }

    companion object {
        const val SAMPLE_RATE = 44100
    }
}
