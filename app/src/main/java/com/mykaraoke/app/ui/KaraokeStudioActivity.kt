package com.mykaraoke.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.load
import com.dotmelo.music.R
import com.dotmelo.music.databinding.ActivityKaraokeStudioBinding
import com.dotmelo.music.music.LyricsData
import com.dotmelo.music.music.MusicHaptics
import com.dotmelo.music.music.MusicPlayerController
import com.dotmelo.music.music.MusicRepository
import com.dotmelo.music.music.MusicTheme
import com.dotmelo.music.music.MusicThemeManager
import com.dotmelo.music.music.MusicTrack
import com.mykaraoke.app.audio.AudioRoutingHelper
import com.mykaraoke.app.audio.KaraokeRecorderMixer
import com.mykaraoke.app.data.repository.RecordingsRepository
import com.mykaraoke.app.data.repository.SavedRecording
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class KaraokeStudioActivity : AppCompatActivity() {

    private lateinit var binding: ActivityKaraokeStudioBinding
    private lateinit var theme: MusicTheme
    private lateinit var recorderMixer: KaraokeRecorderMixer
    private lateinit var recordingsRepository: RecordingsRepository
    private var previewPlayer: ExoPlayer? = null
    private var playingRecordingUri: Uri? = null
    private var isPreviewPlaying: Boolean = false
    private var recordingsCache: List<SavedRecording> = emptyList()

    private var showingRecordingsTab: Boolean = false
    private var loadedLyricsTrackId: String = ""
    private var currentLyrics: LyricsData = LyricsData()
    private val lyricRows = mutableListOf<Pair<Long, TextView>>()
    private var lyricsOffsetMs: Long = 0L
    private var lastActiveLyricIdx: Int = -1
    private var userSeeking: Boolean = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioManager: AudioManager? = null
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshEarphoneBanner()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshEarphoneBanner()
        }
    }

    private val micPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.RECORD_AUDIO] == true
        if (granted) {
            startRecordingSession()
        } else {
            Toast.makeText(this, "Microphone permission is required to record vocals.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityKaraokeStudioBinding.inflate(layoutInflater)
        setContentView(binding.root)

        MusicPlayerController.init(this)
        theme = MusicThemeManager.current(this)
        recorderMixer = KaraokeRecorderMixer(applicationContext)
        recordingsRepository = RecordingsRepository(applicationContext)
        audioManager = getSystemService(AudioManager::class.java)
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = theme.isLight
            isAppearanceLightNavigationBars = theme.isLight
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.ksRoot) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val padH = (16f * resources.displayMetrics.density).toInt()
            v.setPadding(padH, bars.top + (6f * resources.displayMetrics.density).toInt(), padH, bars.bottom)
            insets
        }

        applyTheme()
        setupListeners()
        refreshEarphoneBanner()
        observeState()
        refreshRecordings()

        if (intent?.getBooleanExtra(EXTRA_OPEN_RECORDINGS, false) == true) {
            switchTab(showRecordings = true)
        }
    }

    private fun applyTheme() {
        val dp = resources.displayMetrics.density
        val ink = theme.primaryTextColor
        val muted = theme.mutedTextColor
        val accent = theme.accentColor

        binding.ksRoot.background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(theme.bgTopColor, theme.bgBottomColor)
        )
        binding.ksBackBtn.imageTintList = ColorStateList.valueOf(ink)
        binding.ksTitle.setTextColor(ink)
        binding.ksSubtitle.setTextColor(muted)
        binding.ksTrackTitle.setTextColor(ink)
        binding.ksTrackArtist.setTextColor(muted)
        binding.ksLyricsHeader.setTextColor(ink)
        binding.ksOffsetLabel.setTextColor(muted)
        binding.ksElapsed.setTextColor(muted)
        binding.ksDuration.setTextColor(muted)
        binding.ksPitchLabel.setTextColor(ink)
        binding.ksSpeedLabel.setTextColor(ink)
        binding.ksMusicVolLabel.setTextColor(muted)
        binding.ksMicGainLabel.setTextColor(muted)
        binding.ksEchoLabel.setTextColor(muted)
        binding.ksVocalCutSwitch.setTextColor(ink)
        binding.ksMonitorSwitch.setTextColor(muted)
        binding.ksRefreshLyricsBtn.imageTintList = ColorStateList.valueOf(ink)

        binding.ksTrackCard.background = MusicThemeManager.cardDrawable(theme, 16f, dp)
        binding.ksLyricsCard.background = MusicThemeManager.cardDrawable(theme, 18f, dp)
        binding.ksConsoleCard.background = MusicThemeManager.cardDrawable(theme, 18f, dp)

        binding.ksPlayPauseBtn.background = MusicThemeManager.ctaDrawable(theme, 20f, dp)
        binding.ksPlayPauseBtn.imageTintList = ColorStateList.valueOf(MusicThemeManager.ctaTextColor(theme))

        val chipBg = MusicThemeManager.pillDrawable(theme.elevatedColor, theme.strokeColor, 10f, dp)
        binding.ksOffsetMinus.background = chipBg
        binding.ksOffsetMinus.setTextColor(ink)
        binding.ksOffsetPlus.background = chipBg.constantState?.newDrawable()?.mutate() ?: chipBg
        binding.ksOffsetPlus.setTextColor(ink)
        binding.ksRefreshRecBtn.background = chipBg.constantState?.newDrawable()?.mutate() ?: chipBg
        binding.ksRefreshRecBtn.setTextColor(accent)
        binding.ksRecFolderInfo.setTextColor(muted)

        val seekTint = ColorStateList.valueOf(accent)
        listOf(
            binding.ksSeekBar,
            binding.ksPitchSeek,
            binding.ksSpeedSeek,
            binding.ksMusicVolSeek,
            binding.ksMicGainSeek,
            binding.ksEchoSeek
        ).forEach { sb ->
            sb.progressTintList = seekTint
            sb.thumbTintList = seekTint
        }

        updateTabPills()
        updateRecordButtonUi(isRecording = recorderMixer.isRecording.value, durationMs = recorderMixer.recordingDurationMs.value)
    }

    private fun updateTabPills() {
        val dp = resources.displayMetrics.density
        val activeBg = MusicThemeManager.ctaDrawable(theme, 15f, dp)
        val activeText = MusicThemeManager.ctaTextColor(theme)
        val inactiveBg = MusicThemeManager.pillDrawable(theme.elevatedColor, theme.strokeColor, 15f, dp)
        val inactiveText = theme.mutedTextColor

        binding.ksTabStudio.background = if (!showingRecordingsTab) activeBg else inactiveBg
        binding.ksTabStudio.setTextColor(if (!showingRecordingsTab) activeText else inactiveText)
        binding.ksTabRecordings.background = if (showingRecordingsTab) activeBg.constantState?.newDrawable()?.mutate() ?: activeBg
        else inactiveBg.constantState?.newDrawable()?.mutate() ?: inactiveBg
        binding.ksTabRecordings.setTextColor(if (showingRecordingsTab) activeText else inactiveText)
    }

    private fun switchTab(showRecordings: Boolean) {
        showingRecordingsTab = showRecordings
        binding.ksStudioWrap.isVisible = !showRecordings
        binding.ksRecordingsWrap.isVisible = showRecordings
        updateTabPills()
        if (showRecordings) {
            refreshRecordings()
        }
    }

    private fun setupListeners() {
        binding.ksBackBtn.setOnClickListener {
            MusicHaptics.tick(it)
            finish()
        }
        binding.ksTabStudio.setOnClickListener {
            MusicHaptics.tick(it)
            switchTab(false)
        }
        binding.ksTabRecordings.setOnClickListener {
            MusicHaptics.tick(it)
            switchTab(true)
        }
        binding.ksEarphoneCheckBtn.setOnClickListener {
            MusicHaptics.tick(it)
            refreshEarphoneBanner()
        }
        binding.ksPlayPauseBtn.setOnClickListener {
            MusicHaptics.click(it)
            stopRecordingPreviewIfPlaying()
            MusicPlayerController.togglePlayPause()
        }
        binding.ksRefreshLyricsBtn.setOnClickListener {
            MusicHaptics.tick(it)
            MusicPlayerController.state.value.currentTrack?.let { tr ->
                loadedLyricsTrackId = ""
                loadLyricsFor(tr, force = true)
            }
        }
        binding.ksOffsetMinus.setOnClickListener {
            MusicHaptics.tick(it)
            lyricsOffsetMs -= 500L
            updateOffsetLabel()
        }
        binding.ksOffsetPlus.setOnClickListener {
            MusicHaptics.tick(it)
            lyricsOffsetMs += 500L
            updateOffsetLabel()
        }
        binding.ksRefreshRecBtn.setOnClickListener {
            MusicHaptics.tick(it)
            refreshRecordings()
        }

        binding.ksSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val dur = MusicPlayerController.state.value.durationMs.coerceAtLeast(1L)
                    binding.ksElapsed.text = formatMs((progress * dur) / 1000L)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                userSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                userSeeking = false
                val dur = MusicPlayerController.state.value.durationMs.coerceAtLeast(0L)
                if (dur > 0L) {
                    MusicPlayerController.seekTo(((seekBar?.progress ?: 0) * dur) / 1000L)
                }
            }
        })

        // Vocal Cut toggle (syncs immediately with ExoPlayer VocalRemoverAudioProcessor)
        binding.ksVocalCutSwitch.isChecked = MusicPlayerController.isVocalCutEnabled()
        binding.ksVocalCutSwitch.setOnCheckedChangeListener { v, checked ->
            MusicHaptics.tick(v)
            MusicPlayerController.setVocalCutEnabled(checked)
        }

        // Live Ear Monitor toggle
        binding.ksMonitorSwitch.isChecked = recorderMixer.liveMonitorEnabled.value
        binding.ksMonitorSwitch.setOnCheckedChangeListener { v, checked ->
            MusicHaptics.tick(v)
            recorderMixer.setLiveMonitorEnabled(checked)
        }

        // Pitch semitones (-6..+6)
        val initPitch = MusicPlayerController.pitchSemitones.value.roundToInt().coerceIn(-6, 6)
        binding.ksPitchSeek.progress = initPitch + 6
        binding.ksPitchLabel.text = formatPitchLabel(initPitch)
        binding.ksPitchSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val st = progress - 6
                binding.ksPitchLabel.text = formatPitchLabel(st)
                if (fromUser) {
                    MusicPlayerController.setPitchSemitones(st.toFloat())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Speed (0.75x..1.25x in 0.05 steps -> 0..10)
        val initSpeed = MusicPlayerController.state.value.playbackSpeed.coerceIn(0.75f, 1.25f)
        binding.ksSpeedSeek.progress = ((initSpeed - 0.75f) / 0.05f).roundToInt().coerceIn(0, 10)
        binding.ksSpeedLabel.text = String.format(Locale.US, "Speed: %.2fx", initSpeed)
        binding.ksSpeedSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val spd = 0.75f + (progress * 0.05f)
                binding.ksSpeedLabel.text = String.format(Locale.US, "Speed: %.2fx", spd)
                if (fromUser) {
                    MusicPlayerController.setPlaybackSpeed(spd)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Music Volume (0..100%)
        val initMusicVol = (MusicPlayerController.musicVolume.value * 100f).roundToInt().coerceIn(0, 100)
        binding.ksMusicVolSeek.progress = initMusicVol
        binding.ksMusicVolLabel.text = "Music $initMusicVol%"
        binding.ksMusicVolSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                binding.ksMusicVolLabel.text = "Music $progress%"
                if (fromUser) {
                    MusicPlayerController.setMusicVolume(progress / 100f)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Mic Gain (0.0x..2.5x -> 0..25)
        val initMic = (recorderMixer.micGain.value * 10f).roundToInt().coerceIn(0, 25)
        binding.ksMicGainSeek.progress = initMic
        binding.ksMicGainLabel.text = String.format(Locale.US, "Mic %.1fx", initMic / 10f)
        binding.ksMicGainSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val g = progress / 10f
                binding.ksMicGainLabel.text = String.format(Locale.US, "Mic %.1fx", g)
                if (fromUser) {
                    recorderMixer.setMicGain(g)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Echo (0..100%)
        val initEcho = (recorderMixer.echoAmount.value * 100f).roundToInt().coerceIn(0, 100)
        binding.ksEchoSeek.progress = initEcho
        binding.ksEchoLabel.text = "Echo $initEcho%"
        binding.ksEchoSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                binding.ksEchoLabel.text = "Echo $progress%"
                if (fromUser) {
                    recorderMixer.setEchoAmount(progress / 100f)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        binding.ksRecordBtn.setOnClickListener {
            MusicHaptics.confirm(it)
            if (recorderMixer.isRecording.value) {
                recorderMixer.stopRecording()
            } else {
                requestMicAndStartRecording()
            }
        }
    }

    private fun observeState() {
        lifecycleScope.launch {
            MusicPlayerController.state.collectLatest { st ->
                val tr = st.currentTrack
                if (tr == null) {
                    binding.ksTrackTitle.text = "No song playing"
                    binding.ksTrackArtist.text = "Pick any song in DotMelo or record solo"
                    binding.ksTrackArt.setImageResource(R.drawable.ic_music)
                } else {
                    binding.ksTrackTitle.text = tr.title
                    binding.ksTrackArtist.text = "${tr.artist} • ${tr.displayQualityBadge()}"
                    if (tr.imageUrl.isNotBlank()) {
                        binding.ksTrackArt.load(tr.imageUrl) {
                            crossfade(true)
                            placeholder(R.drawable.ic_music)
                            error(R.drawable.ic_music)
                        }
                    } else {
                        binding.ksTrackArt.setImageResource(R.drawable.ic_music)
                    }
                    if (tr.id != loadedLyricsTrackId) {
                        lyricsOffsetMs = 0L
                        updateOffsetLabel()
                        loadLyricsFor(tr, force = false)
                    }
                }

                binding.ksPlayPauseBtn.setImageResource(
                    if (st.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow_solid
                )

                val dur = st.durationMs.coerceAtLeast(0L)
                val pos = st.positionMs.coerceIn(0L, dur.coerceAtLeast(0L))
                if (!userSeeking) {
                    binding.ksElapsed.text = formatMs(pos)
                    binding.ksDuration.text = formatMs(dur)
                    binding.ksSeekBar.progress = if (dur > 0L) ((pos * 1000L) / dur).toInt().coerceIn(0, 1000) else 0
                }
                val speedProg = ((st.playbackSpeed.coerceIn(0.75f, 1.25f) - 0.75f) / 0.05f).roundToInt().coerceIn(0, 10)
                if (abs(binding.ksSpeedSeek.progress - speedProg) > 0 && !binding.ksSpeedSeek.isPressed) {
                    binding.ksSpeedSeek.progress = speedProg
                }
                highlightActiveLyric(pos)
            }
        }

        lifecycleScope.launch {
            MusicPlayerController.vocalCutEnabled.collectLatest { enabled ->
                if (binding.ksVocalCutSwitch.isChecked != enabled) {
                    binding.ksVocalCutSwitch.isChecked = enabled
                }
            }
        }

        lifecycleScope.launch {
            recorderMixer.isRecording.collectLatest { rec ->
                updateRecordButtonUi(rec, recorderMixer.recordingDurationMs.value)
            }
        }

        lifecycleScope.launch {
            recorderMixer.recordingDurationMs.collectLatest { dur ->
                if (recorderMixer.isRecording.value) {
                    updateRecordButtonUi(true, dur)
                }
            }
        }
    }

    private fun loadLyricsFor(track: MusicTrack, force: Boolean) {
        if (!force && track.id == loadedLyricsTrackId) return
        loadedLyricsTrackId = track.id
        lyricRows.clear()
        lastActiveLyricIdx = -1
        binding.ksLyricsContainer.removeAllViews()
        binding.ksLyricsHeader.text = "LOADING LYRICS..."
        addCenteredHint("Fetching synced lyrics from 5 providers...")

        lifecycleScope.launch {
            val fetched = runCatching { MusicRepository.fetchLyrics(track) }.getOrDefault(LyricsData())
            if (loadedLyricsTrackId != track.id) return@launch
            currentLyrics = fetched
            renderLyrics(fetched)
        }
    }

    private fun renderLyrics(data: LyricsData) {
        lyricRows.clear()
        lastActiveLyricIdx = -1
        binding.ksLyricsContainer.removeAllViews()

        when {
            data.syncedLines.isNotEmpty() -> {
                binding.ksLyricsHeader.text = "SYNCED LYRICS (TAP TO SEEK)"
                data.syncedLines.forEach { line ->
                    val tv = TextView(this).apply {
                        text = line.text
                        textSize = 15.5f
                        gravity = Gravity.CENTER
                        setTextColor(theme.mutedTextColor)
                        setPadding(16, 12, 16, 12)
                        setOnClickListener {
                            MusicHaptics.tick(it)
                            val target = (line.timeMs - lyricsOffsetMs).coerceAtLeast(0L)
                            MusicPlayerController.seekTo(target)
                        }
                    }
                    lyricRows.add(line.timeMs to tv)
                    binding.ksLyricsContainer.addView(tv)
                }
            }
            data.plainLyrics.isNotBlank() -> {
                binding.ksLyricsHeader.text = "LYRICS (PLAIN)"
                val tv = TextView(this).apply {
                    text = data.plainLyrics
                    textSize = 14.5f
                    gravity = Gravity.CENTER
                    setTextColor(theme.primaryTextColor)
                    setLineSpacing(6f, 1.15f)
                    setPadding(16, 12, 16, 16)
                }
                binding.ksLyricsContainer.addView(tv)
            }
            else -> {
                binding.ksLyricsHeader.text = "LYRICS"
                addCenteredHint("No lyrics found for this song.\nTap refresh to retry or sing along freely!")
            }
        }
    }

    private fun addCenteredHint(msg: String) {
        val tv = TextView(this).apply {
            text = msg
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(theme.mutedTextColor)
            setPadding(24, 48, 24, 48)
        }
        binding.ksLyricsContainer.addView(tv)
    }

    private fun highlightActiveLyric(posMs: Long) {
        if (lyricRows.isEmpty()) return
        val effectivePos = posMs + lyricsOffsetMs
        var idx = -1
        for (i in lyricRows.indices) {
            if (lyricRows[i].first <= effectivePos) idx = i else break
        }
        if (idx == lastActiveLyricIdx) return
        val prev = lastActiveLyricIdx
        lastActiveLyricIdx = idx
        if (prev in lyricRows.indices) {
            val prevTv = lyricRows[prev].second
            prevTv.setTextColor(theme.mutedTextColor)
            prevTv.setTypeface(null, Typeface.NORMAL)
            prevTv.textSize = 15.5f
            prevTv.background = null
        }
        if (idx in lyricRows.indices) {
            val curTv = lyricRows[idx].second
            curTv.setTextColor(theme.accentColor)
            curTv.setTypeface(null, Typeface.BOLD)
            curTv.textSize = 18f
            curTv.background = MusicThemeManager.pillDrawable(
                ColorUtils.setAlphaComponent(theme.accentColor, 26),
                Color.TRANSPARENT,
                10f,
                resources.displayMetrics.density
            )
            binding.ksLyricsScroll.post {
                val targetY = (curTv.top - binding.ksLyricsScroll.height / 3).coerceAtLeast(0)
                binding.ksLyricsScroll.smoothScrollTo(0, targetY)
            }
        }
    }

    private fun updateOffsetLabel() {
        binding.ksOffsetLabel.text = String.format(
            Locale.US,
            "%s%.1fs",
            if (lyricsOffsetMs >= 0) "+" else "",
            lyricsOffsetMs / 1000f
        )
        highlightActiveLyric(MusicPlayerController.state.value.positionMs)
    }

    private fun refreshEarphoneBanner() {
        val status = AudioRoutingHelper.checkEarphonesConnected(this)
        val dp = resources.displayMetrics.density
        if (status.isConnected) {
            val green = Color.parseColor("#10B981")
            binding.ksEarphoneBanner.background = MusicThemeManager.pillDrawable(
                ColorUtils.setAlphaComponent(green, 30),
                ColorUtils.setAlphaComponent(green, 100),
                12f,
                dp
            )
            binding.ksEarphoneIcon.setImageResource(R.drawable.ic_mic_on)
            binding.ksEarphoneIcon.imageTintList = ColorStateList.valueOf(green)
            binding.ksEarphoneText.setTextColor(green)
            val label = status.deviceLabel?.let { " ($it)" } ?: ""
            binding.ksEarphoneText.text = "Earphones ready$label — feedback-safe recording"
            binding.ksEarphoneCheckBtn.setTextColor(green)
        } else {
            val amber = Color.parseColor("#F59E0B")
            binding.ksEarphoneBanner.background = MusicThemeManager.pillDrawable(
                ColorUtils.setAlphaComponent(amber, 32),
                ColorUtils.setAlphaComponent(amber, 110),
                12f,
                dp
            )
            binding.ksEarphoneIcon.setImageResource(R.drawable.ic_mic_off)
            binding.ksEarphoneIcon.imageTintList = ColorStateList.valueOf(amber)
            binding.ksEarphoneText.setTextColor(amber)
            binding.ksEarphoneText.text = "Wear wired or Bluetooth earphones before recording to avoid mic feedback."
            binding.ksEarphoneCheckBtn.setTextColor(amber)
        }
    }

    private fun requestMicAndStartRecording() {
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val needsWrite = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (hasMic && !needsWrite) {
            startRecordingSession()
        } else {
            val req = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }.toTypedArray()
            micPermLauncher.launch(req)
        }
    }

    private fun startRecordingSession() {
        stopRecordingPreviewIfPlaying()
        refreshEarphoneBanner()
        val track = MusicPlayerController.state.value.currentTrack
        val titleHint = track?.title ?: "KaraokeMix"
        recorderMixer.startRecording(
            titleHint = titleHint,
            musicTapBuffer = if (track != null) MusicPlayerController.musicPcmTapBuffer else null,
            musicVolumeProvider = { MusicPlayerController.musicVolume.value },
            onFinished = { result ->
                mainHandler.post {
                    result.onSuccess { rec ->
                        Toast.makeText(this, "Saved: ${rec.displayName} in Music/MyKaraoke/", Toast.LENGTH_LONG).show()
                        refreshRecordings()
                    }.onFailure { err ->
                        Toast.makeText(this, "Recording failed: ${err.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    private fun updateRecordButtonUi(isRecording: Boolean, durationMs: Long) {
        val dp = resources.displayMetrics.density
        if (isRecording) {
            val red = Color.parseColor("#EF4444")
            binding.ksRecordBtn.background = MusicThemeManager.pillDrawable(red, Color.TRANSPARENT, 23f, dp)
            binding.ksRecordIcon.setImageResource(R.drawable.ic_mic_off)
            binding.ksRecordIcon.imageTintList = ColorStateList.valueOf(Color.WHITE)
            binding.ksRecordLabel.setTextColor(Color.WHITE)
            binding.ksRecordLabel.text = "STOP & SAVE (${formatMs(durationMs)})"
        } else {
            binding.ksRecordBtn.background = MusicThemeManager.ctaDrawable(theme, 23f, dp)
            binding.ksRecordIcon.setImageResource(R.drawable.ic_mic_on)
            val txtColor = MusicThemeManager.ctaTextColor(theme)
            binding.ksRecordIcon.imageTintList = ColorStateList.valueOf(txtColor)
            binding.ksRecordLabel.setTextColor(txtColor)
            binding.ksRecordLabel.text = "RECORD & MIX (.M4A)"
        }
    }

    private fun refreshRecordings() {
        lifecycleScope.launch {
            recordingsCache = recordingsRepository.loadRecordings()
            binding.ksTabRecordings.text = "Takes (${recordingsCache.size})"
            renderRecordingsList()
        }
    }

    private fun ensurePreviewPlayer(): ExoPlayer {
        previewPlayer?.let { return it }
        return ExoPlayer.Builder(applicationContext).build().also { p ->
            p.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    isPreviewPlaying = isPlaying
                    renderRecordingsList()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        isPreviewPlaying = false
                        p.seekTo(0L)
                        p.pause()
                        renderRecordingsList()
                    }
                }
            })
            previewPlayer = p
        }
    }

    private fun stopRecordingPreviewIfPlaying() {
        previewPlayer?.pause()
        isPreviewPlaying = false
        playingRecordingUri = null
    }

    private fun togglePlayRecording(rec: SavedRecording) {
        if (MusicPlayerController.state.value.isPlaying) {
            MusicPlayerController.togglePlayPause()
        }
        val p = ensurePreviewPlayer()
        if (playingRecordingUri == rec.uri) {
            if (p.isPlaying) p.pause() else p.play()
        } else {
            playingRecordingUri = rec.uri
            p.setMediaItem(MediaItem.fromUri(rec.uri))
            p.prepare()
            p.play()
        }
        renderRecordingsList()
    }

    private fun renderRecordingsList() {
        val list = binding.ksRecordingsList
        list.removeAllViews()
        val dp = resources.displayMetrics.density

        if (recordingsCache.isEmpty()) {
            val tv = TextView(this).apply {
                text = "No karaoke recordings saved yet.\nTap \"RECORD & MIX (.M4A)\" in the Studio tab!"
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(theme.mutedTextColor)
                setPadding(24, 64, 24, 64)
            }
            list.addView(tv)
            return
        }

        recordingsCache.forEach { rec ->
            val isCurrent = rec.uri == playingRecordingUri
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = MusicThemeManager.cardDrawable(theme, 14f, dp)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (8f * dp).toInt()
                }
                layoutParams = lp
                setPadding((10f * dp).toInt(), (10f * dp).toInt(), (8f * dp).toInt(), (10f * dp).toInt())
            }

            val playBtn = ImageButton(this).apply {
                val sz = (38f * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(sz, sz)
                background = if (isCurrent) {
                    MusicThemeManager.ctaDrawable(theme, 19f, dp)
                } else {
                    MusicThemeManager.pillDrawable(theme.elevatedColor, theme.strokeColor, 19f, dp)
                }
                setImageResource(if (isCurrent && isPreviewPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow_solid)
                imageTintList = ColorStateList.valueOf(
                    if (isCurrent) MusicThemeManager.ctaTextColor(theme) else theme.primaryTextColor
                )
                setPadding((9f * dp).toInt(), (9f * dp).toInt(), (9f * dp).toInt(), (9f * dp).toInt())
                contentDescription = "Play/Pause"
                setOnClickListener {
                    MusicHaptics.click(it)
                    togglePlayRecording(rec)
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (10f * dp).toInt()
                    marginEnd = (6f * dp).toInt()
                }
            }
            val titleTv = TextView(this).apply {
                text = rec.title
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(theme.primaryTextColor)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            val sizeKb = (rec.sizeBytes / 1024L).coerceAtLeast(0L)
            val metaTv = TextView(this).apply {
                text = "${formatMs(rec.durationMs)} • ${if (sizeKb >= 1024) String.format(Locale.US, "%.1f MB", sizeKb / 1024f) else "$sizeKb KB"}"
                textSize = 11f
                setTextColor(theme.mutedTextColor)
                maxLines = 1
            }
            textCol.addView(titleTv)
            textCol.addView(metaTv)

            val btnSz = (36f * dp).toInt()
            val renameBtn = ImageButton(this).apply {
                layoutParams = LinearLayout.LayoutParams(btnSz, btnSz)
                setBackgroundColor(Color.TRANSPARENT)
                setImageResource(R.drawable.ic_edit)
                imageTintList = ColorStateList.valueOf(theme.mutedTextColor)
                setPadding((8f * dp).toInt(), (8f * dp).toInt(), (8f * dp).toInt(), (8f * dp).toInt())
                contentDescription = "Rename"
                setOnClickListener { showRenameDialog(rec) }
            }
            val shareBtn = ImageButton(this).apply {
                layoutParams = LinearLayout.LayoutParams(btnSz, btnSz)
                setBackgroundColor(Color.TRANSPARENT)
                setImageResource(R.drawable.ic_share)
                imageTintList = ColorStateList.valueOf(theme.accentColor)
                setPadding((8f * dp).toInt(), (8f * dp).toInt(), (8f * dp).toInt(), (8f * dp).toInt())
                contentDescription = "Share"
                setOnClickListener {
                    val shareIntent = recordingsRepository.buildShareIntent(rec)
                    startActivity(Intent.createChooser(shareIntent, "Share Karaoke Recording"))
                }
            }
            val deleteBtn = ImageButton(this).apply {
                layoutParams = LinearLayout.LayoutParams(btnSz, btnSz)
                setBackgroundColor(Color.TRANSPARENT)
                setImageResource(R.drawable.ic_delete)
                imageTintList = ColorStateList.valueOf(Color.parseColor("#EF4444"))
                setPadding((8f * dp).toInt(), (8f * dp).toInt(), (8f * dp).toInt(), (8f * dp).toInt())
                contentDescription = "Delete"
                setOnClickListener { showDeleteDialog(rec) }
            }

            row.addView(playBtn)
            row.addView(textCol)
            row.addView(renameBtn)
            row.addView(shareBtn)
            row.addView(deleteBtn)
            list.addView(row)
        }
    }

    private fun showRenameDialog(rec: SavedRecording) {
        val input = EditText(this).apply {
            setText(rec.title)
            setSelection(text.length)
            setPadding(36, 24, 36, 24)
        }
        AlertDialog.Builder(this)
            .setTitle("Rename Recording")
            .setView(input)
            .setPositiveButton("Rename") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotBlank()) {
                    lifecycleScope.launch {
                        val ok = recordingsRepository.renameRecording(rec, newName)
                        Toast.makeText(
                            this@KaraokeStudioActivity,
                            if (ok) "Renamed recording" else "Could not rename recording",
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshRecordings()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDeleteDialog(rec: SavedRecording) {
        AlertDialog.Builder(this)
            .setTitle("Delete Recording?")
            .setMessage("Permanently delete \"${rec.fileName}\"?")
            .setPositiveButton("Delete") { _, _ ->
                lifecycleScope.launch {
                    if (playingRecordingUri == rec.uri) {
                        previewPlayer?.stop()
                        playingRecordingUri = null
                    }
                    val ok = recordingsRepository.deleteRecording(rec)
                    Toast.makeText(
                        this@KaraokeStudioActivity,
                        if (ok) "Deleted recording" else "Could not delete recording",
                        Toast.LENGTH_SHORT
                    ).show()
                    refreshRecordings()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun formatPitchLabel(st: Int): String =
        if (st > 0) "Pitch: +$st st" else "Pitch: $st st"

    private fun formatMs(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val m = totalSec / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%d:%02d", m, s)
    }

    override fun onDestroy() {
        super.onDestroy()
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        if (recorderMixer.isRecording.value) {
            recorderMixer.stopRecording()
        }
        previewPlayer?.release()
        previewPlayer = null
    }

    companion object {
        const val EXTRA_OPEN_RECORDINGS = "extra_open_recordings"

        fun launch(context: Context, openRecordings: Boolean = false) {
            val intent = Intent(context, KaraokeStudioActivity::class.java).apply {
                putExtra(EXTRA_OPEN_RECORDINGS, openRecordings)
            }
            context.startActivity(intent)
        }
    }
}
