package com.mykaraoke.app.audio

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessorChain
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.mykaraoke.app.data.sources.SimpMusicCatalogSource
import okhttp3.OkHttpClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.pow

@OptIn(UnstableApi::class)
class KaraokeAudioPlayer(context: Context) {

    private val appContext = context.applicationContext

    private val vocalRemoverProcessor = VocalRemoverAudioProcessor()
    private val studioFxProcessor = StudioAudioFxProcessor()
    private val sonicProcessor = SonicAudioProcessor()
    val musicPcmTapBuffer = PcmRingBuffer()

    var onTrackEnded: (() -> Unit)? = null

    private var tappedSampleRate = 44100
    private var tappedChannelCount = 2
    private var tappedEncoding = C.ENCODING_PCM_16BIT

    private val teeProcessor = TeeAudioProcessor(object : TeeAudioProcessor.AudioBufferSink {
        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
            tappedSampleRate = sampleRateHz
            tappedChannelCount = channelCount
            tappedEncoding = encoding
            musicPcmTapBuffer.clear()
        }

        override fun handleBuffer(buffer: ByteBuffer) {
            if (tappedEncoding == C.ENCODING_PCM_16BIT) {
                musicPcmTapBuffer.writeStereoOrMonoPcm(
                    source = buffer,
                    sampleRateHz = tappedSampleRate,
                    channelCount = tappedChannelCount
                )
            }
        }
    })

    private val processorChain = object : AudioProcessorChain {
        private val processors = arrayOf<AudioProcessor>(
            vocalRemoverProcessor,
            studioFxProcessor,
            sonicProcessor,
            teeProcessor
        )

        override fun getAudioProcessors(): Array<AudioProcessor> = processors

        override fun applyPlaybackParameters(playbackParameters: PlaybackParameters): PlaybackParameters {
            sonicProcessor.setSpeed(playbackParameters.speed)
            sonicProcessor.setPitch(playbackParameters.pitch)
            return playbackParameters
        }

        override fun applySkipSilenceEnabled(skipSilenceEnabled: Boolean): Boolean = false

        override fun getMediaDuration(playoutDuration: Long): Long =
            sonicProcessor.getMediaDuration(playoutDuration)

        override fun getSkippedOutputFrameCount(): Long = 0L
    }

    private val renderersFactory = object : DefaultRenderersFactory(appContext) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean
        ): AudioSink {
            return DefaultAudioSink.Builder(context)
                .setAudioProcessorChain(processorChain)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(false)
                .build()
        }
    }

    private val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(8_000, 20_000, 1_500, 3_000)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

    private val httpClient = OkHttpClient.Builder().build()

    private val mediaSourceFactory = DefaultMediaSourceFactory(
        DefaultDataSource.Factory(
            appContext,
            ResolvingDataSource.Factory(OkHttpDataSource.Factory(httpClient)) { spec ->
                val headers = SimpMusicCatalogSource.mediaHeadersForUrl(spec.uri.toString())
                if (headers.isEmpty()) spec
                else spec.buildUpon().setHttpRequestHeaders(spec.httpRequestHeaders + headers).build()
            }
        )
    )

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext, renderersFactory)
        .setMediaSourceFactory(mediaSourceFactory)
        .setLoadControl(loadControl)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .build()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _vocalCutEnabled = MutableStateFlow(false)
    val vocalCutEnabled: StateFlow<Boolean> = _vocalCutEnabled.asStateFlow()

    private val _pitchSemitones = MutableStateFlow(0f)
    val pitchSemitones: StateFlow<Float> = _pitchSemitones.asStateFlow()

    private val _speed = MutableStateFlow(1.0f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _musicVolume = MutableStateFlow(0.85f)
    val musicVolume: StateFlow<Float> = _musicVolume.asStateFlow()

    private val _bassBoost = MutableStateFlow(0f)
    val bassBoost: StateFlow<Float> = _bassBoost.asStateFlow()

    private val _spatial8dEnabled = MutableStateFlow(false)
    val spatial8dEnabled: StateFlow<Boolean> = _spatial8dEnabled.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            _positionMs.value = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0 && dur != C.TIME_UNSET) {
                _durationMs.value = dur
            }
            if (exoPlayer.isPlaying) {
                handler.postDelayed(this, 100L)
            }
        }
    }

    init {
        exoPlayer.volume = _musicVolume.value
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                handler.removeCallbacks(ticker)
                if (isPlaying) {
                    handler.post(ticker)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val dur = exoPlayer.duration
                    if (dur > 0 && dur != C.TIME_UNSET) {
                        _durationMs.value = dur
                    }
                    _positionMs.value = exoPlayer.currentPosition.coerceAtLeast(0L)
                } else if (playbackState == Player.STATE_ENDED) {
                    _isPlaying.value = false
                    handler.removeCallbacks(ticker)
                    onTrackEnded?.invoke()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _errorMessage.value = error.localizedMessage ?: "Playback error"
                _isPlaying.value = false
            }
        })
    }

    fun loadAndPlay(uriString: String, autoPlay: Boolean = true) {
        if (uriString.isBlank()) return
        _errorMessage.value = null
        val mediaItem = MediaItem.fromUri(Uri.parse(uriString))
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = autoPlay
        applyAudioParams()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun play() {
        exoPlayer.play()
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        exoPlayer.seekTo(clamped)
        _positionMs.value = clamped
    }

    fun setVocalCut(enabled: Boolean) {
        _vocalCutEnabled.value = enabled
        vocalRemoverProcessor.vocalCutEnabled = enabled
    }

    fun setBassBoost(amount: Float) {
        val clamped = amount.coerceIn(0f, 1f)
        _bassBoost.value = clamped
        studioFxProcessor.bassBoostAmount = clamped
    }

    fun setSpatial8d(enabled: Boolean) {
        _spatial8dEnabled.value = enabled
        studioFxProcessor.spatial8dEnabled = enabled
    }

    fun setPitchSemitones(semitones: Float) {
        val clamped = semitones.coerceIn(-6f, 6f)
        _pitchSemitones.value = clamped
        applyAudioParams()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.25f)
        _speed.value = clamped
        applyAudioParams()
    }

    fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _musicVolume.value = clamped
        exoPlayer.volume = clamped
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun applyAudioParams() {
        val pitchFactor = 2.0.pow(_pitchSemitones.value / 12.0).toFloat()
        exoPlayer.playbackParameters = PlaybackParameters(_speed.value, pitchFactor)
    }

    fun release() {
        handler.removeCallbacks(ticker)
        musicPcmTapBuffer.isCapturing = false
        exoPlayer.release()
    }
}
