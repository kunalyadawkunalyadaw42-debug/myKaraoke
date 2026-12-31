package com.mykaraoke.app.ui

import android.app.Application
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.mykaraoke.app.audio.AudioRoutingHelper
import com.mykaraoke.app.audio.EarphoneStatus
import com.mykaraoke.app.audio.KaraokeAudioPlayer
import com.mykaraoke.app.audio.KaraokeRecorderMixer
import com.mykaraoke.app.data.db.PlaylistWithSongs
import com.mykaraoke.app.data.db.SongEntity
import com.mykaraoke.app.data.lyrics.LrcParser
import com.mykaraoke.app.data.lyrics.ParsedLyrics
import com.mykaraoke.app.data.repository.HomeFeedFilter
import com.mykaraoke.app.data.repository.KaraokeRepository
import com.mykaraoke.app.data.repository.MusicCatalogRepository
import com.mykaraoke.app.data.repository.RecordingsRepository
import com.mykaraoke.app.data.repository.SavedRecording
import com.mykaraoke.app.data.repository.toUnifiedTrack
import com.mykaraoke.app.data.sources.MusicSourceType
import com.mykaraoke.app.data.sources.SimpMusicCatalogSource
import com.mykaraoke.app.data.sources.UnifiedTrack
import com.mykaraoke.app.ui.components.PlayerStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    HOME("Home"),
    MIX("Mix"),
    LIBRARY("Library")
}

enum class LibrarySection(val title: String) {
    FAVORITES("Favorites"),
    RECENT("Recently Played"),
    DOWNLOADED("Downloaded"),
    PLAYLISTS("My Playlists")
}

enum class RepeatMode { OFF, ALL, ONE }

enum class LyricsFontSize(val label: String, val sp: Int) {
    SMALL("S", 15),
    MEDIUM("M", 19),
    LARGE("L", 24)
}

class KaraokeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val repository = KaraokeRepository(appContext)
    val catalogRepository = MusicCatalogRepository(appContext, repository)
    val recordingsRepository = RecordingsRepository(appContext)
    val studioPlayer = KaraokeAudioPlayer(appContext)
    val recorderMixer = KaraokeRecorderMixer(appContext)

    // --- Navigation & Modals ---
    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isImportSheetOpen = MutableStateFlow(false)
    val isImportSheetOpen: StateFlow<Boolean> = _isImportSheetOpen.asStateFlow()

    // --- Status Banner / Snackbar ---
    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // --- Top Bar Connectivity & Mic Pill ---
    private val _isConnected = MutableStateFlow(checkNetworkConnected())
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    // --- Earphone Detection ---
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val _earphoneStatus = MutableStateFlow(AudioRoutingHelper.checkEarphonesConnected(appContext))
    val earphoneStatus: StateFlow<EarphoneStatus> = _earphoneStatus.asStateFlow()

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshEarphoneStatus()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshEarphoneStatus()
        }
    }

    // --- Room Library Flows ---
    val allSongs: StateFlow<List<SongEntity>> = repository.observeAllSongs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteSongs: StateFlow<List<SongEntity>> = repository.observeFavoriteSongs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentSongs: StateFlow<List<SongEntity>> = repository.observeRecentSongs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playlistsWithSongs: StateFlow<List<PlaylistWithSongs>> = repository.observePlaylistsWithSongs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // --- Home Feed State ---
    private val _homeFilter = MutableStateFlow(HomeFeedFilter.ALL)
    val homeFilter: StateFlow<HomeFeedFilter> = _homeFilter.asStateFlow()

    private val _homeTracks = MutableStateFlow<List<UnifiedTrack>>(emptyList())
    val homeTracks: StateFlow<List<UnifiedTrack>> = _homeTracks.asStateFlow()

    private val _isLoadingHome = MutableStateFlow(false)
    val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

    // --- Multi-Source Search State ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<UnifiedTrack>>(emptyList())
    val searchResults: StateFlow<List<UnifiedTrack>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    // --- Import Link State ---
    private val _isImportingLink = MutableStateFlow(false)
    val isImportingLink: StateFlow<Boolean> = _isImportingLink.asStateFlow()

    // --- Library Sub-section State ---
    private val _selectedLibrarySection = MutableStateFlow<LibrarySection?>(null)
    val selectedLibrarySection: StateFlow<LibrarySection?> = _selectedLibrarySection.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId.asStateFlow()

    private val _isScanningDevice = MutableStateFlow(false)
    val isScanningDevice: StateFlow<Boolean> = _isScanningDevice.asStateFlow()

    // --- Active Track & Mix (Karaoke) State ---
    private val _currentTrack = MutableStateFlow<UnifiedTrack?>(null)
    val currentTrack: StateFlow<UnifiedTrack?> = _currentTrack.asStateFlow()

    private val _isResolvingTrack = MutableStateFlow(false)
    val isResolvingTrack: StateFlow<Boolean> = _isResolvingTrack.asStateFlow()

    private val _mixLyrics = MutableStateFlow(ParsedLyrics(emptyList(), isSynced = false))
    val mixLyrics: StateFlow<ParsedLyrics> = _mixLyrics.asStateFlow()

    private val _mixRawLyrics = MutableStateFlow("")
    val mixRawLyrics: StateFlow<String> = _mixRawLyrics.asStateFlow()

    private val _mixLyricsOffsetMs = MutableStateFlow(0L)
    val mixLyricsOffsetMs: StateFlow<Long> = _mixLyricsOffsetMs.asStateFlow()

    private val _isFetchingLyrics = MutableStateFlow(false)
    val isFetchingLyrics: StateFlow<Boolean> = _isFetchingLyrics.asStateFlow()

    private val _lyricsNote = MutableStateFlow<String?>(null)
    val lyricsNote: StateFlow<String?> = _lyricsNote.asStateFlow()

    private val _lyricsFontSize = MutableStateFlow(LyricsFontSize.MEDIUM)
    val lyricsFontSize: StateFlow<LyricsFontSize> = _lyricsFontSize.asStateFlow()

    private val _autoScrollSpeed = MutableStateFlow(1.0f)
    val autoScrollSpeed: StateFlow<Float> = _autoScrollSpeed.asStateFlow()

    private val _ytPositionMs = MutableStateFlow(0L)
    val ytPositionMs: StateFlow<Long> = _ytPositionMs.asStateFlow()

    private val _ytIsPlaying = MutableStateFlow(false)
    val ytIsPlaying: StateFlow<Boolean> = _ytIsPlaying.asStateFlow()

    // --- Saved Recordings (Music/MyKaraoke/) + Mini Player ---
    private val _recordings = MutableStateFlow<List<SavedRecording>>(emptyList())
    val recordings: StateFlow<List<SavedRecording>> = _recordings.asStateFlow()

    private val recordingsPlayer: ExoPlayer = ExoPlayer.Builder(appContext).build()
    private val _playingRecordingUri = MutableStateFlow<Uri?>(null)
    val playingRecordingUri: StateFlow<Uri?> = _playingRecordingUri.asStateFlow()

    private val _isRecordingPlaying = MutableStateFlow(false)
    val isRecordingPlaying: StateFlow<Boolean> = _isRecordingPlaying.asStateFlow()

    private val prefs = appContext.getSharedPreferences("mykaraoke_prefs", Context.MODE_PRIVATE)

    private val _playerStyle = MutableStateFlow(PlayerStyle.fromKey(prefs.getString("player_style", null)))
    val playerStyle: StateFlow<PlayerStyle> = _playerStyle.asStateFlow()

    private val _ytLoggedIn = MutableStateFlow(!prefs.getString("yt_cookie", null).isNullOrBlank())
    val ytLoggedIn: StateFlow<Boolean> = _ytLoggedIn.asStateFlow()

    private val _isYouTubeLoginOpen = MutableStateFlow(false)
    val isYouTubeLoginOpen: StateFlow<Boolean> = _isYouTubeLoginOpen.asStateFlow()

    private val _playbackQueue = MutableStateFlow<List<UnifiedTrack>>(emptyList())
    val playbackQueue: StateFlow<List<UnifiedTrack>> = _playbackQueue.asStateFlow()

    private val _queueIndex = MutableStateFlow(-1)
    val queueIndex: StateFlow<Int> = _queueIndex.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private var lowRamBufferMode = true
    private var homeLoadJob: Job? = null

    init {
        val savedCookie = prefs.getString("yt_cookie", null)
        if (!savedCookie.isNullOrBlank()) {
            SimpMusicCatalogSource.setCookie(savedCookie)
        }
        studioPlayer.onTrackEnded = { handleTrackEnded() }
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, Handler(Looper.getMainLooper()))
        refreshRecordings()
        refreshHomeFeed(HomeFeedFilter.ALL)

        recordingsPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isRecordingPlaying.value = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    _isRecordingPlaying.value = false
                    recordingsPlayer.seekTo(0L)
                    recordingsPlayer.pause()
                }
            }
        })
    }

    fun setPlayerStyle(style: PlayerStyle) {
        _playerStyle.value = style
        prefs.edit().putString("player_style", style.key).apply()
    }

    fun cyclePlayerStyle() {
        val all = PlayerStyle.entries
        val next = all[(all.indexOf(_playerStyle.value) + 1) % all.size]
        setPlayerStyle(next)
        _statusBanner.value = "Player style: ${next.label}"
    }

    fun openYouTubeLogin() { _isYouTubeLoginOpen.value = true }
    fun closeYouTubeLogin() { _isYouTubeLoginOpen.value = false }

    fun saveYouTubeCookie(cookie: String) {
        val clean = cookie.trim()
        if (clean.contains("SID=") || clean.contains("SAPISID=") || clean.contains("LOGIN_INFO=")) {
            prefs.edit().putString("yt_cookie", clean).apply()
            SimpMusicCatalogSource.setCookie(clean)
            _ytLoggedIn.value = true
            _isYouTubeLoginOpen.value = false
            _statusBanner.value = "YouTube Music account connected!"
            refreshHomeFeed(_homeFilter.value)
        } else {
            _statusBanner.value = "Please finish signing in before tapping Save."
        }
    }

    fun signOutYouTube() {
        prefs.edit().remove("yt_cookie").apply()
        SimpMusicCatalogSource.setCookie(null)
        _ytLoggedIn.value = false
        _statusBanner.value = "Signed out of YouTube Music account"
    }

    fun toggleShuffle() {
        _shuffleEnabled.value = !_shuffleEnabled.value
        _statusBanner.value = if (_shuffleEnabled.value) "Shuffle ON" else "Shuffle OFF"
    }

    fun cycleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _statusBanner.value = "Repeat: ${_repeatMode.value.name}"
    }

    fun skipNext() {
        val q = _playbackQueue.value
        if (q.isEmpty()) return
        val nextIdx = if (_shuffleEnabled.value && q.size > 1) {
            q.indices.filter { it != _queueIndex.value }.random()
        } else {
            (_queueIndex.value + 1).let { if (it >= q.size) 0 else it }
        }
        _queueIndex.value = nextIdx
        openTrackInMix(q[nextIdx], openMixTab = false)
    }

    fun skipPrevious() {
        val q = _playbackQueue.value
        if (q.isEmpty()) return
        if (studioPlayer.positionMs.value > 3500L) {
            studioPlayer.seekTo(0L)
            return
        }
        val prevIdx = (_queueIndex.value - 1).let { if (it < 0) q.lastIndex else it }
        _queueIndex.value = prevIdx
        openTrackInMix(q[prevIdx], openMixTab = false)
    }

    fun removeFromQueue(index: Int) {
        val q = _playbackQueue.value.toMutableList()
        if (index !in q.indices) return
        q.removeAt(index)
        _playbackQueue.value = q
        val cur = _queueIndex.value
        _queueIndex.value = when {
            q.isEmpty() -> -1
            index < cur -> (cur - 1).coerceAtLeast(0)
            index == cur -> cur.coerceAtMost(q.lastIndex)
            else -> cur
        }
    }

    private fun handleTrackEnded() {
        val q = _playbackQueue.value
        when (_repeatMode.value) {
            RepeatMode.ONE -> {
                studioPlayer.seekTo(0L)
                studioPlayer.play()
            }
            RepeatMode.ALL -> if (q.isNotEmpty()) skipNext()
            RepeatMode.OFF -> {
                val next = _queueIndex.value + 1
                if (next in q.indices) {
                    _queueIndex.value = next
                    openTrackInMix(q[next], openMixTab = false)
                }
            }
        }
    }

    private fun checkNetworkConnected(): Boolean {
        return try {
            val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    fun refreshConnectivity() {
        _isConnected.value = checkNetworkConnected()
    }

    fun refreshEarphoneStatus() {
        _earphoneStatus.value = AudioRoutingHelper.checkEarphonesConnected(appContext)
    }

    // --- Navigation Actions ---
    fun selectTab(tab: AppTab) {
        _isSearchOpen.value = false
        _currentTab.value = tab
        if (tab == AppTab.LIBRARY) {
            refreshRecordings()
        }
        if (tab == AppTab.MIX) {
            refreshEarphoneStatus()
        }
    }

    fun openSearch() {
        _isSearchOpen.value = true
    }

    fun closeSearch() {
        _isSearchOpen.value = false
    }

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun openImportSheet() {
        _isImportSheetOpen.value = true
    }

    fun closeImportSheet() {
        _isImportSheetOpen.value = false
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    // --- Home Feed Actions ---
    fun setHomeFilter(filter: HomeFeedFilter) {
        if (_homeFilter.value == filter && _homeTracks.value.isNotEmpty()) return
        _homeFilter.value = filter
        refreshHomeFeed(filter)
    }

    fun refreshHomeFeed(filter: HomeFeedFilter = _homeFilter.value) {
        homeLoadJob?.cancel()
        homeLoadJob = viewModelScope.launch {
            _isLoadingHome.value = true
            refreshConnectivity()
            try {
                val tracks = catalogRepository.fetchHomeFeed(filter, allSongs.value)
                _homeTracks.value = tracks
            } catch (_: Exception) {
            } finally {
                _isLoadingHome.value = false
            }
        }
    }

    // --- Multi-Source Search Actions ---
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun performMultiSourceSearch(query: String = _searchQuery.value) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isSearching.value = true
            refreshConnectivity()
            // Immediately show instant local matches while remote libraries load
            val instantLocal = allSongs.value
                .filter {
                    it.title.contains(query.trim(), ignoreCase = true) ||
                        it.artist.contains(query.trim(), ignoreCase = true)
                }
                .map { it.toUnifiedTrack() }
            if (instantLocal.isNotEmpty()) {
                _searchResults.value = instantLocal
            }
            try {
                _searchResults.value = catalogRepository.searchAllSources(query, allSongs.value)
            } catch (_: Exception) {
                if (_searchResults.value.isEmpty()) {
                    _statusBanner.value = "Search failed"
                }
            } finally {
                _isSearching.value = false
            }
        }
    }

    // --- Import Link (Spotify / YouTube / JioSaavn) ---
    fun importLink(url: String, onSuccessClose: () -> Unit = {}) {
        if (url.isBlank() || _isImportingLink.value) return
        viewModelScope.launch {
            _isImportingLink.value = true
            try {
                val res = catalogRepository.importAnyLink(url)
                res.onSuccess { outcome ->
                    _statusBanner.value = "Imported \"${outcome.title}\" (${outcome.tracks.size} track(s), ${outcome.lyricsCount} lyrics)"
                    onSuccessClose()
                    outcome.tracks.firstOrNull()?.let { firstTrack ->
                        openTrackInMix(firstTrack, openMixTab = true)
                    }
                }.onFailure { err ->
                    _statusBanner.value = err.message ?: "Could not import link"
                }
            } catch (t: Throwable) {
                _statusBanner.value = t.message ?: "Could not import link"
            } finally {
                _isImportingLink.value = false
            }
        }
    }

    // --- Unified Playback & Mix (Karaoke) ---
    fun openTrackInMix(
        track: UnifiedTrack,
        openMixTab: Boolean = true,
        queue: List<UnifiedTrack>? = null
    ) {
        if (!queue.isNullOrEmpty()) {
            _playbackQueue.value = queue
            _queueIndex.value = queue.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: 0
        } else if (_playbackQueue.value.none { it.id == track.id }) {
            _playbackQueue.value = _playbackQueue.value + track
            _queueIndex.value = _playbackQueue.value.lastIndex
        } else {
            _queueIndex.value = _playbackQueue.value.indexOfFirst { it.id == track.id }
        }
        viewModelScope.launch {
            recordingsPlayer.pause()
            _playingRecordingUri.value = null
            _isResolvingTrack.value = true
            _lyricsNote.value = null
            _ytPositionMs.value = 0L
            _ytIsPlaying.value = false

            if (openMixTab) {
                _isSearchOpen.value = false
                _currentTab.value = AppTab.MIX
            }

            try {
                val resolved = catalogRepository.resolvePlayableTrack(track)
                val persistedId = persistOrFindSongId(resolved)
                val storedSong = persistedId?.let { repository.getSongById(it) }

                val finalTrack = resolved.copy(
                    localSongId = persistedId ?: resolved.localSongId,
                    isFavorite = storedSong?.isFavorite ?: resolved.isFavorite,
                    cachedLyrics = storedSong?.lrcLyrics?.takeIf { it.isNotBlank() } ?: resolved.cachedLyrics
                )
                _currentTrack.value = finalTrack
                if (persistedId != null) {
                    repository.markSongPlayed(persistedId)
                }

                // Start playback in ExoPlayer if streamUrl is ready; otherwise Mix embeds YouTubePlayerView
                if (finalTrack.streamUrl.isNotBlank()) {
                    studioPlayer.loadAndPlay(finalTrack.streamUrl, autoPlay = true)
                } else if (finalTrack.youtubeVideoId != null) {
                    studioPlayer.pause()
                } else {
                    _statusBanner.value = "No playable audio stream found for \"${finalTrack.title}\""
                }

                // Auto-load cached/local/LRCLIB synced lyrics
                if (finalTrack.cachedLyrics.isNotBlank()) {
                    _mixRawLyrics.value = finalTrack.cachedLyrics
                    _mixLyrics.value = LrcParser.parse(finalTrack.cachedLyrics)
                    _lyricsNote.value = "Loaded cached lyrics"
                } else if (storedSong != null) {
                    val localOrCached = repository.loadCachedOrLocalLyrics(storedSong)
                    if (localOrCached.isNotBlank()) {
                        _mixRawLyrics.value = localOrCached
                        _mixLyrics.value = LrcParser.parse(localOrCached)
                        _lyricsNote.value = "Loaded local .lrc"
                    } else {
                        fetchLyricsForCurrentTrack()
                    }
                } else {
                    _mixRawLyrics.value = ""
                    _mixLyrics.value = ParsedLyrics(emptyList(), isSynced = false)
                    fetchLyricsForCurrentTrack()
                }
            } catch (t: Throwable) {
                _statusBanner.value = t.message ?: "Failed to load track"
            } finally {
                _isResolvingTrack.value = false
            }
        }
    }

    private suspend fun persistOrFindSongId(track: UnifiedTrack): Long? {
        if (track.localSongId != null) return track.localSongId
        val existingByUri = if (track.streamUrl.isNotBlank()) {
            repository.getSongById(0L) // no-op; use dao via find
            null
        } else null
        return existingByUri ?: repository.insertOrUpdateTrack(track.toSongEntity())
    }

    fun toggleMiniPlayerPlayPause() {
        val track = _currentTrack.value ?: return
        if (track.streamUrl.isNotBlank()) {
            studioPlayer.togglePlayPause()
        } else {
            _currentTab.value = AppTab.MIX
        }
    }

    fun toggleTrackFavorite(track: UnifiedTrack) {
        viewModelScope.launch {
            val id = track.localSongId ?: persistOrFindSongId(track) ?: return@launch
            val song = repository.getSongById(id) ?: return@launch
            repository.toggleFavorite(song)
            val newFav = !song.isFavorite
            if (_currentTrack.value?.id == track.id || _currentTrack.value?.localSongId == id) {
                _currentTrack.value = _currentTrack.value?.copy(localSongId = id, isFavorite = newFav)
            }
            _homeTracks.value = _homeTracks.value.map {
                if (it.id == track.id) it.copy(localSongId = id, isFavorite = newFav) else it
            }
            _searchResults.value = _searchResults.value.map {
                if (it.id == track.id) it.copy(localSongId = id, isFavorite = newFav) else it
            }
        }
    }

    fun toggleSongEntityFavorite(song: SongEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(song)
            if (_currentTrack.value?.localSongId == song.id) {
                _currentTrack.value = _currentTrack.value?.copy(isFavorite = !song.isFavorite)
            }
        }
    }

    // --- Lyrics Actions in Mix ---
    fun fetchLyricsForCurrentTrack() {
        val track = _currentTrack.value ?: return
        if (_isFetchingLyrics.value) return
        viewModelScope.launch {
            _isFetchingLyrics.value = true
            _lyricsNote.value = "Fetching synced lyrics from LRCLIB..."
            try {
                val res = repository.fetchLyricsDirect(track.title, track.artist)
                if (res != null && res.lyrics.isNotBlank()) {
                    _mixRawLyrics.value = res.lyrics
                    _mixLyrics.value = LrcParser.parse(res.lyrics)
                    _lyricsNote.value = "Loaded from ${res.source}"
                    track.localSongId?.let { id ->
                        repository.saveManualLyrics(id, res.lyrics)
                    }
                } else {
                    _lyricsNote.value = "No lyrics found on LRCLIB — try Paste"
                }
            } catch (_: Exception) {
                _lyricsNote.value = "Failed to fetch lyrics — try Paste"
            } finally {
                _isFetchingLyrics.value = false
            }
        }
    }

    fun saveManualLyrics(rawLyrics: String) {
        val track = _currentTrack.value
        _mixRawLyrics.value = rawLyrics
        _mixLyrics.value = LrcParser.parse(rawLyrics)
        _lyricsNote.value = "Saved custom lyrics"
        viewModelScope.launch {
            track?.localSongId?.let { repository.saveManualLyrics(it, rawLyrics) }
        }
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        _mixLyricsOffsetMs.value += deltaMs
    }

    fun cycleLyricsFontSize() {
        _lyricsFontSize.value = when (_lyricsFontSize.value) {
            LyricsFontSize.SMALL -> LyricsFontSize.MEDIUM
            LyricsFontSize.MEDIUM -> LyricsFontSize.LARGE
            LyricsFontSize.LARGE -> LyricsFontSize.SMALL
        }
    }

    fun setAutoScrollSpeed(speed: Float) {
        _autoScrollSpeed.value = speed.coerceIn(0.5f, 2.0f)
    }

    fun updateYouTubePlayback(seconds: Float, isPlaying: Boolean) {
        _ytPositionMs.value = (seconds * 1000f).toLong().coerceAtLeast(0L)
        _ytIsPlaying.value = isPlaying
    }

    // --- Mic & Recording Actions (Top bar MIC pill + Mix Record button) ---
    fun toggleRecordingOrMicFromTopBar(onNeedPermission: (() -> Unit) -> Unit) {
        if (recorderMixer.isRecording.value) {
            stopRecording()
        } else {
            onNeedPermission {
                startMixOrSoloRecording()
            }
        }
    }

    fun startMixOrSoloRecording() {
        if (recorderMixer.isRecording.value) return
        val track = _currentTrack.value
        val titleHint = track?.title ?: "KaraokeMix"
        val hasExoStream = track?.streamUrl?.isNotBlank() == true
        refreshEarphoneStatus()
        recorderMixer.startRecording(
            titleHint = titleHint,
            musicTapBuffer = if (hasExoStream) studioPlayer.musicPcmTapBuffer else null,
            musicVolumeProvider = { studioPlayer.musicVolume.value },
            onFinished = { result ->
                viewModelScope.launch {
                    result.onSuccess { rec ->
                        _statusBanner.value = "Saved: ${rec.displayName} in Music/MyKaraoke/"
                        refreshRecordings()
                    }.onFailure { err ->
                        _statusBanner.value = "Recording failed: ${err.message}"
                    }
                }
            }
        )
    }

    fun stopRecording() {
        recorderMixer.stopRecording()
    }

    // --- Library & Playlists ---
    fun selectLibrarySection(section: LibrarySection?) {
        _selectedLibrarySection.value = section
        if (section != LibrarySection.PLAYLISTS) {
            _selectedPlaylistId.value = null
        }
        if (section == LibrarySection.DOWNLOADED) {
            refreshRecordings()
        }
    }

    fun selectPlaylist(playlistId: Long?) {
        _selectedPlaylistId.value = playlistId
    }

    fun importLocalAudioUris(uris: List<Uri>, openFirstInMix: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val ids = repository.importLocalAudioUris(uris)
            if (ids.isNotEmpty()) {
                _statusBanner.value = "Added ${ids.size} local track(s)"
                refreshHomeFeed()
                if (openFirstInMix) {
                    repository.getSongById(ids.first())?.let { song ->
                        openTrackInMix(song.toUnifiedTrack(), openMixTab = true)
                    }
                }
            }
        }
    }

    fun scanDeviceAudio() {
        if (_isScanningDevice.value) return
        viewModelScope.launch {
            _isScanningDevice.value = true
            try {
                val count = repository.scanDeviceAudioFiles()
                _statusBanner.value = if (count > 0) {
                    "Found $count local audio track(s)"
                } else {
                    "Local audio library up to date"
                }
                if (count > 0) refreshHomeFeed()
            } finally {
                _isScanningDevice.value = false
            }
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name)
            _statusBanner.value = "Created playlist \"$name\""
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch { repository.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            if (_selectedPlaylistId.value == playlistId) _selectedPlaylistId.value = null
            repository.deletePlaylist(playlistId)
        }
    }

    fun addCurrentTrackToPlaylist(playlistId: Long) {
        val track = _currentTrack.value ?: return
        viewModelScope.launch {
            val songId = track.localSongId ?: persistOrFindSongId(track) ?: return@launch
            repository.addSongToPlaylist(playlistId, songId)
            _statusBanner.value = "Added to playlist"
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, songId)
            _statusBanner.value = "Added to playlist"
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { repository.removeSongFromPlaylist(playlistId, songId) }
    }

    // --- Saved Recordings Actions ---
    fun refreshRecordings() {
        viewModelScope.launch {
            _recordings.value = recordingsRepository.loadRecordings()
        }
    }

    fun togglePlayRecording(recording: SavedRecording) {
        studioPlayer.pause()
        if (_playingRecordingUri.value == recording.uri) {
            if (recordingsPlayer.isPlaying) {
                recordingsPlayer.pause()
            } else {
                recordingsPlayer.play()
            }
        } else {
            _playingRecordingUri.value = recording.uri
            recordingsPlayer.setMediaItem(MediaItem.fromUri(recording.uri))
            recordingsPlayer.prepare()
            recordingsPlayer.play()
        }
    }

    fun renameRecording(recording: SavedRecording, newTitle: String) {
        viewModelScope.launch {
            val ok = recordingsRepository.renameRecording(recording, newTitle)
            _statusBanner.value = if (ok) "Renamed recording" else "Could not rename recording"
            refreshRecordings()
        }
    }

    fun deleteRecording(recording: SavedRecording) {
        viewModelScope.launch {
            if (_playingRecordingUri.value == recording.uri) {
                recordingsPlayer.stop()
                _playingRecordingUri.value = null
            }
            val ok = recordingsRepository.deleteRecording(recording)
            _statusBanner.value = if (ok) "Deleted recording" else "Could not delete recording"
            refreshRecordings()
        }
    }

    fun isLowRamMode(): Boolean = lowRamBufferMode

    override fun onCleared() {
        super.onCleared()
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        recorderMixer.stopRecording()
        studioPlayer.release()
        recordingsPlayer.release()
    }
}
