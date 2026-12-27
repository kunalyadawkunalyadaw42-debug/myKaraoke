package com.mykaraoke.app.ui

import android.app.Application
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.dotmelo.music.download.OfflineDownloadManager
import com.dotmelo.music.download.OfflineMediaItem
import com.dotmelo.music.music.ArtistProfileActivity
import com.dotmelo.music.music.MusicLibraryStore.ListeningStatsSummary
import com.dotmelo.music.music.LyricsData
import com.dotmelo.music.music.MusicArtist
import com.dotmelo.music.music.MusicAudioFx
import com.dotmelo.music.music.MusicCollection
import com.dotmelo.music.music.MusicFlowActivity
import com.dotmelo.music.music.MusicLibraryStore
import com.dotmelo.music.music.MusicPlaybackState
import com.dotmelo.music.music.MusicPlayerActivity
import com.dotmelo.music.music.MusicPlayerController
import com.dotmelo.music.music.MusicRepository
import com.dotmelo.music.music.MusicSourceFilter
import com.dotmelo.music.music.MusicThemeManager
import com.dotmelo.music.music.MusicTrack
import com.dotmelo.music.music.MusicUserPlaylist
import com.dotmelo.music.music.MusicVideoLauncher
import com.dotmelo.music.music.SongDnaHelper
import com.dotmelo.music.music.SongDnaInfo
import com.dotmelo.music.music.SpotifySource
import com.dotmelo.music.music.YouTubeNewPipeSource
import com.mykaraoke.app.audio.AudioRoutingHelper
import com.mykaraoke.app.audio.EarphoneStatus
import com.mykaraoke.app.audio.KaraokeRecorderMixer
import com.mykaraoke.app.audio.LiveMicPassthrough
import com.mykaraoke.app.data.AccountTasteManager
import com.mykaraoke.app.data.CrossPlatformLikeEntry
import com.mykaraoke.app.data.CrossPlatformLikeSync
import com.mykaraoke.app.data.LinkedAccountState
import com.mykaraoke.app.data.LinkedSource
import com.mykaraoke.app.data.importer.YouTubeHelper
import com.mykaraoke.app.data.lyrics.LrcParser
import com.mykaraoke.app.data.lyrics.LyricLine
import com.mykaraoke.app.data.lyrics.ParsedLyrics
import com.mykaraoke.app.data.repository.RecordingsRepository
import com.mykaraoke.app.data.repository.SavedRecording
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(val label: String) {
    HOME("Home"),
    MIX("Mix"),
    LIBRARY("Library")
}

enum class HomeFeedFilter(val label: String) {
    ALL("All"),
    MOOD("Mood"),
    KARAOKE("Karaoke"),
    VIDEOS("Videos")
}

enum class LibrarySection(val title: String) {
    FAVORITES("Favorites"),
    RECENT("Recently Played"),
    DOWNLOADED("Downloaded"),
    PLAYLISTS("My Playlists")
}

enum class LyricsFontSize(val label: String, val sp: Int) {
    SMALL("S", 15),
    MEDIUM("M", 19),
    LARGE("L", 24)
}

class KaraokeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val recordingsRepository = RecordingsRepository(appContext)
    val recorderMixer = KaraokeRecorderMixer(appContext)
    val liveMic = LiveMicPassthrough()

    // DotMelo shared player state
    val playbackState: StateFlow<MusicPlaybackState> = MusicPlayerController.state
    val vocalCutEnabled: StateFlow<Boolean> = MusicPlayerController.vocalCutEnabled
    val pitchSemitones: StateFlow<Float> = MusicPlayerController.pitchSemitones
    val musicVolume: StateFlow<Float> = MusicPlayerController.musicVolume

    // Navigation & Modals
    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isLinkedAccountsOpen = MutableStateFlow(false)
    val isLinkedAccountsOpen: StateFlow<Boolean> = _isLinkedAccountsOpen.asStateFlow()

    val linkedAccounts: StateFlow<Map<LinkedSource, LinkedAccountState>> = AccountTasteManager.accounts
    val syncToFavorites: StateFlow<Boolean> = AccountTasteManager.syncToFavorites
    val platformLikeEntries: StateFlow<List<CrossPlatformLikeEntry>> = CrossPlatformLikeSync.entries

    private val _syncingSources = MutableStateFlow<Set<LinkedSource>>(emptySet())
    val syncingSources: StateFlow<Set<LinkedSource>> = _syncingSources.asStateFlow()

    private val _tasteArtists = MutableStateFlow<List<String>>(emptyList())
    val tasteArtists: StateFlow<List<String>> = _tasteArtists.asStateFlow()

    private val _isRefreshingLibrary = MutableStateFlow(false)
    val isRefreshingLibrary: StateFlow<Boolean> = _isRefreshingLibrary.asStateFlow()

    private var homeRefreshCycle = 0
    private var searchRefreshCycle = 0
    private val seenHomeTrackIds = LinkedHashSet<String>()

    private val _isImportSheetOpen = MutableStateFlow(false)
    val isImportSheetOpen: StateFlow<Boolean> = _isImportSheetOpen.asStateFlow()

    private val _isImportingLink = MutableStateFlow(false)
    val isImportingLink: StateFlow<Boolean> = _isImportingLink.asStateFlow()

    private val _activeCollection = MutableStateFlow<Pair<MusicCollection, List<MusicTrack>>?>(null)
    val activeCollection: StateFlow<Pair<MusicCollection, List<MusicTrack>>?> = _activeCollection.asStateFlow()

    private val _isLoadingCollection = MutableStateFlow(false)
    val isLoadingCollection: StateFlow<Boolean> = _isLoadingCollection.asStateFlow()

    private val _songDnaInfo = MutableStateFlow<SongDnaInfo?>(null)
    val songDnaInfo: StateFlow<SongDnaInfo?> = _songDnaInfo.asStateFlow()

    private val _isLoadingSongDna = MutableStateFlow(false)
    val isLoadingSongDna: StateFlow<Boolean> = _isLoadingSongDna.asStateFlow()

    private val _addToPlaylistTrack = MutableStateFlow<MusicTrack?>(null)
    val addToPlaylistTrack: StateFlow<MusicTrack?> = _addToPlaylistTrack.asStateFlow()

    // Status Banner
    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Connectivity & Earphones
    private val _isConnected = MutableStateFlow(checkNetworkConnected())
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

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

    // Home Feed (DotMelo Multi-Source)
    private val _homeFilter = MutableStateFlow(HomeFeedFilter.ALL)
    val homeFilter: StateFlow<HomeFeedFilter> = _homeFilter.asStateFlow()

    private val _homeTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val homeTracks: StateFlow<List<MusicTrack>> = _homeTracks.asStateFlow()

    private val _homeCollections = MutableStateFlow<List<MusicCollection>>(emptyList())
    val homeCollections: StateFlow<List<MusicCollection>> = _homeCollections.asStateFlow()

    private val _homeArtists = MutableStateFlow<List<MusicArtist>>(emptyList())
    val homeArtists: StateFlow<List<MusicArtist>> = _homeArtists.asStateFlow()

    private val _isLoadingHome = MutableStateFlow(false)
    val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

    // Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilter = MutableStateFlow(MusicSourceFilter.ALL)
    val searchFilter: StateFlow<MusicSourceFilter> = _searchFilter.asStateFlow()

    private val _searchResults = MutableStateFlow<List<MusicTrack>>(emptyList())
    val searchResults: StateFlow<List<MusicTrack>> = _searchResults.asStateFlow()

    private val _searchArtists = MutableStateFlow<List<MusicArtist>>(emptyList())
    val searchArtists: StateFlow<List<MusicArtist>> = _searchArtists.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    // Library
    private val _selectedLibrarySection = MutableStateFlow<LibrarySection?>(null)
    val selectedLibrarySection: StateFlow<LibrarySection?> = _selectedLibrarySection.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<String?>(null)
    val selectedPlaylistId: StateFlow<String?> = _selectedPlaylistId.asStateFlow()

    private val _likedTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val likedTracks: StateFlow<List<MusicTrack>> = _likedTracks.asStateFlow()

    private val _recentTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val recentTracks: StateFlow<List<MusicTrack>> = _recentTracks.asStateFlow()

    private val _playlists = MutableStateFlow<List<MusicUserPlaylist>>(emptyList())
    val playlists: StateFlow<List<MusicUserPlaylist>> = _playlists.asStateFlow()

    private val _localTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val localTracks: StateFlow<List<MusicTrack>> = _localTracks.asStateFlow()

    private val _offlineDownloads = MutableStateFlow<List<OfflineMediaItem>>(emptyList())
    val offlineDownloads: StateFlow<List<OfflineMediaItem>> = _offlineDownloads.asStateFlow()

    private val _listeningStats = MutableStateFlow(ListeningStatsSummary(0, 0, emptyList(), emptyList()))
    val listeningStats: StateFlow<ListeningStatsSummary> = _listeningStats.asStateFlow()

    private val _isScanningDevice = MutableStateFlow(false)
    val isScanningDevice: StateFlow<Boolean> = _isScanningDevice.asStateFlow()

    // Mix / Lyrics (DotMelo 5-provider synced lyrics + manual paste override)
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

    private val _stereoWidth = MutableStateFlow(MusicThemeManager.getStereoWidth(appContext))
    val stereoWidth: StateFlow<Float> = _stereoWidth.asStateFlow()

    private val _bassBoost = MutableStateFlow(MusicThemeManager.getBassBoost(appContext))
    val bassBoost: StateFlow<Int> = _bassBoost.asStateFlow()

    private val _loudnessBoost = MutableStateFlow(MusicThemeManager.getLoudnessBoost(appContext))
    val loudnessBoost: StateFlow<Int> = _loudnessBoost.asStateFlow()

    private val _eqPresetId = MutableStateFlow(MusicThemeManager.getEqPreset(appContext))
    val eqPresetId: StateFlow<Int> = _eqPresetId.asStateFlow()

    private val _endlessSmartQueue = MutableStateFlow(true)
    val endlessSmartQueue: StateFlow<Boolean> = _endlessSmartQueue.asStateFlow()

    private val _sleepTimerOption = MutableStateFlow("off")
    val sleepTimerOption: StateFlow<String> = _sleepTimerOption.asStateFlow()

    private var loadedLyricsTrackId: String = ""

    // Settings state mirror
    private val _audioQuality = MutableStateFlow(MusicThemeManager.getAudioQuality(appContext))
    val audioQuality: StateFlow<String> = _audioQuality.asStateFlow()

    private val _crossfadeSec = MutableStateFlow(MusicThemeManager.getCrossfadeSec(appContext))
    val crossfadeSec: StateFlow<Int> = _crossfadeSec.asStateFlow()

    private val _sponsorBlockEnabled = MutableStateFlow(MusicThemeManager.isSponsorBlockEnabled(appContext))
    val sponsorBlockEnabled: StateFlow<Boolean> = _sponsorBlockEnabled.asStateFlow()

    // Recordings (Music/MyKaraoke/)
    private val _recordings = MutableStateFlow<List<SavedRecording>>(emptyList())
    val recordings: StateFlow<List<SavedRecording>> = _recordings.asStateFlow()

    private val recordingsPlayer: ExoPlayer = ExoPlayer.Builder(appContext).build()
    private val _playingRecordingUri = MutableStateFlow<Uri?>(null)
    val playingRecordingUri: StateFlow<Uri?> = _playingRecordingUri.asStateFlow()

    private val _isRecordingPlaying = MutableStateFlow(false)
    val isRecordingPlaying: StateFlow<Boolean> = _isRecordingPlaying.asStateFlow()

    private var homeLoadJob: Job? = null
    private var searchJob: Job? = null

    init {
        MusicPlayerController.init(appContext)
        MusicLibraryStore.ensureLoaded(appContext)
        OfflineDownloadManager.ensureLoaded(appContext)
        AccountTasteManager.ensureLoaded(appContext)
        CrossPlatformLikeSync.ensureLoaded(appContext)
        _tasteArtists.value = AccountTasteManager.getTopTasteArtists(appContext)
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, Handler(Looper.getMainLooper()))

        refreshLibrarySnapshots()
        refreshRecordings()
        refreshHomeFeed(HomeFeedFilter.ALL)

        viewModelScope.launch {
            MusicPlayerController.state.collect { st ->
                _likedTracks.value = MusicPlayerController.getLikedTracks(appContext)
                _recentTracks.value = MusicPlayerController.getRecentTracks(appContext)
                val tr = st.currentTrack
                if (tr != null && tr.id != loadedLyricsTrackId) {
                    _mixLyricsOffsetMs.value = 0L
                    fetchLyricsForTrack(tr, force = false)
                }
            }
        }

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

    fun refreshLibrarySnapshots() {
        _likedTracks.value = MusicPlayerController.getLikedTracks(appContext)
        _recentTracks.value = MusicPlayerController.getRecentTracks(appContext)
        _playlists.value = MusicLibraryStore.getPlaylists(appContext)
        _offlineDownloads.value = OfflineDownloadManager.getAll(appContext)
        _listeningStats.value = MusicLibraryStore.getListeningStats(appContext)
        _searchHistory.value = MusicLibraryStore.searchHistory.value
        _tasteArtists.value = AccountTasteManager.getTopTasteArtists(appContext)
    }

    fun refreshAllLibraryData() {
        viewModelScope.launch {
            _isRefreshingLibrary.value = true
            try {
                val connected = AccountTasteManager.accounts.value.values
                    .filter { it.isConnected }
                    .map { it.source }
                connected.forEach { src ->
                    runCatching { AccountTasteManager.syncSource(appContext, src) }
                }
                refreshLibrarySnapshots()
                refreshRecordings()
                delay(350L)
            } finally {
                _isRefreshingLibrary.value = false
            }
        }
    }

    // --- Navigation ---
    fun selectTab(tab: AppTab) {
        _isSearchOpen.value = false
        _currentTab.value = tab
        if (tab == AppTab.LIBRARY) {
            refreshLibrarySnapshots()
            refreshRecordings()
        }
        if (tab == AppTab.MIX) {
            refreshEarphoneStatus()
        }
    }

    fun openSearch() {
        _isSearchOpen.value = true
        _searchHistory.value = MusicLibraryStore.searchHistory.value
    }

    fun closeSearch() {
        _isSearchOpen.value = false
    }

    fun openSettings() {
        _audioQuality.value = MusicThemeManager.getAudioQuality(appContext)
        _crossfadeSec.value = MusicThemeManager.getCrossfadeSec(appContext)
        _sponsorBlockEnabled.value = MusicThemeManager.isSponsorBlockEnabled(appContext)
        AccountTasteManager.refreshCookieStatuses()
        _tasteArtists.value = AccountTasteManager.getTopTasteArtists(appContext)
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun openLinkedAccounts() {
        AccountTasteManager.refreshCookieStatuses()
        _tasteArtists.value = AccountTasteManager.getTopTasteArtists(appContext)
        _isSettingsOpen.value = false
        _isLinkedAccountsOpen.value = true
    }

    fun closeLinkedAccounts() {
        _isLinkedAccountsOpen.value = false
    }

    fun saveLinkedAccountInput(source: LinkedSource, input: String) {
        AccountTasteManager.saveAccountInput(appContext, source, input)
        _tasteArtists.value = AccountTasteManager.getTopTasteArtists(appContext)
    }

    fun setSyncToFavorites(enabled: Boolean) {
        AccountTasteManager.setSyncToFavorites(appContext, enabled)
    }

    fun onWebLoginCompleted(
        source: LinkedSource,
        signedInHint: Boolean,
        capturedLinks: List<String> = emptyList(),
        capturedTitles: List<String> = emptyList()
    ) {
        AccountTasteManager.markWebLoginUpdated(appContext, source, signedInHint, capturedLinks)
        _statusBanner.value = "Syncing ${source.label} playlists & songs..."
        syncLinkedSource(source, capturedLinks, capturedTitles)
    }

    fun syncLinkedSource(
        source: LinkedSource,
        capturedLinks: List<String> = emptyList(),
        capturedTitles: List<String> = emptyList()
    ) {
        if (_syncingSources.value.contains(source)) return
        viewModelScope.launch {
            _syncingSources.value = _syncingSources.value + source
            try {
                val res = AccountTasteManager.syncSource(appContext, source, capturedLinks, capturedTitles)
                refreshLibrarySnapshots()
                _statusBanner.value = res.message
                if (res.tracks.isNotEmpty()) {
                    refreshHomeFeed(_homeFilter.value, forceRefresh = true)
                }
            } catch (e: Exception) {
                _statusBanner.value = "Sync failed for ${source.label}: ${e.message ?: "error"}"
            } finally {
                _syncingSources.value = _syncingSources.value - source
            }
        }
    }

    fun syncAllLinkedAccounts() {
        val connected = AccountTasteManager.accounts.value.values
            .filter { it.isConnected }
            .map { it.source }
        if (connected.isEmpty()) {
            _statusBanner.value = "Link at least one source first."
            return
        }
        viewModelScope.launch {
            var totalSynced = 0
            var totalPlaylists = 0
            for (src in connected) {
                _syncingSources.value = _syncingSources.value + src
                try {
                    val res = AccountTasteManager.syncSource(appContext, src)
                    totalSynced += res.tracks.size
                    totalPlaylists += res.playlistsImported
                } finally {
                    _syncingSources.value = _syncingSources.value - src
                }
            }
            refreshLibrarySnapshots()
            _statusBanner.value = if (totalSynced > 0) {
                "Synced $totalSynced songs ($totalPlaylists playlist) from ${connected.size} account(s)!"
            } else {
                "Accounts checked. Open Library > My Playlists in Web Login & tap \"Sync Page\"."
            }
            if (totalSynced > 0) {
                refreshHomeFeed(_homeFilter.value, forceRefresh = true)
            }
        }
    }

    fun disconnectLinkedSource(source: LinkedSource) {
        AccountTasteManager.disconnectSource(appContext, source)
        _tasteArtists.value = AccountTasteManager.getTopTasteArtists(appContext)
        _statusBanner.value = "Disconnected ${source.label}"
    }

    fun markPlatformLikeSynced(trackId: String, source: LinkedSource) {
        CrossPlatformLikeSync.markPlatformLiked(appContext, trackId, source)
        _statusBanner.value = "Marked as liked on ${source.label}!"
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

    fun dismissCollectionSheet() {
        _activeCollection.value = null
    }

    fun dismissSongDna() {
        _songDnaInfo.value = null
    }

    fun promptAddToPlaylist(track: MusicTrack) {
        refreshLibrarySnapshots()
        _addToPlaylistTrack.value = track
    }

    fun dismissAddToPlaylist() {
        _addToPlaylistTrack.value = null
    }

    // --- Home Feed (DotMelo Multi-Source + Taste Personalization + Fresh Rotation on Every Refresh) ---
    fun setHomeFilter(filter: HomeFeedFilter) {
        if (_homeFilter.value == filter && _homeTracks.value.isNotEmpty()) return
        _homeFilter.value = filter
        refreshHomeFeed(filter)
    }

    fun refreshHomeFeed(filter: HomeFeedFilter = _homeFilter.value, forceRefresh: Boolean = false) {
        homeLoadJob?.cancel()
        homeLoadJob = viewModelScope.launch {
            _isLoadingHome.value = true
            refreshConnectivity()
            if (forceRefresh) {
                homeRefreshCycle++
                if (seenHomeTrackIds.size > 260) {
                    seenHomeTrackIds.clear()
                }
            }
            val cycle = homeRefreshCycle
            try {
                when (filter) {
                    HomeFeedFilter.ALL -> {
                        val allTaste = AccountTasteManager.getTopTasteArtists(appContext, maxCount = 10)
                        _tasteArtists.value = allTaste
                        val feed = MusicRepository.fetchHomeFeed(forceRefresh = forceRefresh || _homeTracks.value.isEmpty())
                        val artists = runCatching { MusicRepository.fetchPopularArtists() }.getOrDefault(emptyList())
                        _homeArtists.value = if (forceRefresh) artists.shuffled() else artists

                        val baseCollections = (feed.spotifyPlaylists + feed.charts + feed.curatedPlaylists + feed.playlists + feed.newAlbums)
                            .distinctBy { it.id }
                        _homeCollections.value = (if (forceRefresh) baseCollections.shuffled() else baseCollections).take(18)

                        // Rotate fresh discovery pool every pull-to-refresh!
                        val discoveryPool = listOf(
                            "latest hindi songs 2026",
                            "punjabi trending hits",
                            "bollywood romantic hits",
                            "indian lofi chill beats",
                            "english pop top hits",
                            "indie india acoustic",
                            "arijit singh hits",
                            "retro 90s bollywood",
                            "dance party hindi edm",
                            "south indian viral hits",
                            "soulful unplugged songs",
                            "hip hop rap india"
                        )
                        val pickedQuery = discoveryPool[cycle % discoveryPool.size]
                        val freshDiscovery = runCatching {
                            MusicRepository.searchTracks(pickedQuery, limit = 20, filter = MusicSourceFilter.ALL)
                        }.getOrDefault(emptyList())

                        // Also rotate a DIFFERENT Spotify editorial playlist on refresh!
                        val spSpecs = SpotifySource.editorialSpecs
                        val rotatedSpSpec = spSpecs[cycle % spSpecs.size]
                        val rotatedSpotify = runCatching {
                            withContext(Dispatchers.IO) { SpotifySource.fetchPlaylistTracks(rotatedSpSpec.playlistId).second }
                        }.getOrDefault(emptyList())

                        // Rotate taste artists so every refresh surfaces different personalized tracks
                        val tasteTracks = if (allTaste.isNotEmpty()) {
                            val a1 = allTaste[cycle % allTaste.size]
                            val a2 = if (allTaste.size > 1) allTaste[(cycle + 1) % allTaste.size] else ""
                            listOf(a1, a2).filter { it.isNotBlank() }.flatMap { artist ->
                                runCatching {
                                    MusicRepository.searchTracks(artist, limit = 8, filter = MusicSourceFilter.ALL)
                                }.getOrDefault(emptyList())
                            }.distinctBy { it.id }
                        } else emptyList()

                        // Also pull rotated chart tracks
                        val rotatedChartTracks = if (forceRefresh && feed.charts.size > 1) {
                            val chart = feed.charts[cycle % feed.charts.size]
                            runCatching { MusicRepository.fetchCollectionTracks(chart.id, chart.type) }.getOrDefault(emptyList())
                        } else emptyList()

                        val merged = interleaveTracks(
                            freshDiscovery.shuffled(),
                            tasteTracks.shuffled(),
                            rotatedSpotify.shuffled(),
                            rotatedChartTracks.shuffled(),
                            if (forceRefresh) feed.trendingTracks.shuffled() else feed.trendingTracks,
                            if (forceRefresh) feed.spotifyTracks.shuffled() else feed.spotifyTracks,
                            if (forceRefresh) feed.appleChartsTracks.shuffled() else feed.appleChartsTracks,
                            feed.audiusTrending.shuffled(),
                            _localTracks.value
                        )

                        // Prioritize UNSEEN songs at the very top on every refresh!
                        val unseen = merged.filterNot { seenHomeTrackIds.contains(it.id) }
                        val alreadySeen = merged.filter { seenHomeTrackIds.contains(it.id) }
                        val finalList = if (forceRefresh && unseen.isNotEmpty()) {
                            (unseen + alreadySeen).distinctBy { it.id }
                        } else {
                            merged
                        }
                        finalList.take(30).forEach { seenHomeTrackIds.add(it.id) }
                        _homeTracks.value = finalList

                        if (forceRefresh) {
                            val newCount = unseen.size.coerceAtMost(finalList.size)
                            _statusBanner.value = if (newCount > 0) "Refreshed! $newCount new songs loaded" else "Feed refreshed!"
                        }
                    }
                    HomeFeedFilter.MOOD -> {
                        val moodPool = listOf(
                            "acoustic chill romantic hits",
                            "late night lofi hindi",
                            "rainy day soulful songs",
                            "road trip feel good hindi",
                            "soft indie unplugged",
                            "ambient chill English"
                        )
                        val taste = AccountTasteManager.getTopTasteArtists(appContext, maxCount = 3)
                        val base = moodPool[cycle % moodPool.size]
                        val query = if (taste.isNotEmpty() && cycle % 2 == 0) "${taste[cycle % taste.size]} $base" else base
                        val list = MusicRepository.searchTracks(query, limit = 24, filter = MusicSourceFilter.ALL)
                        _homeTracks.value = if (forceRefresh) list.shuffled() else list
                        if (forceRefresh) _statusBanner.value = "Loaded fresh Mood vibes!"
                    }
                    HomeFeedFilter.KARAOKE -> {
                        val karaokePool = listOf(
                            "karaoke instrumental hindi english",
                            "bollywood karaoke track with lyrics",
                            "unplugged acoustic backing track",
                            "english pop karaoke instrumental",
                            "arijit singh karaoke track",
                            "90s hindi karaoke hits"
                        )
                        val q = karaokePool[cycle % karaokePool.size]
                        val list = MusicRepository.searchTracks(q, limit = 24, filter = MusicSourceFilter.YOUTUBE)
                        val saavn = runCatching { MusicRepository.searchTracks("instrumental karaoke", limit = 12, filter = MusicSourceFilter.JIOSAAVN) }.getOrDefault(emptyList())
                        val merged = interleaveTracks(list.shuffled(), saavn.shuffled(), _localTracks.value)
                        _homeTracks.value = merged
                        if (forceRefresh) _statusBanner.value = "Loaded fresh Karaoke tracks!"
                    }
                    HomeFeedFilter.VIDEOS -> {
                        val videoPool = listOf(
                            "Top Official Music Videos 2026",
                            "Latest Bollywood Music Videos",
                            "Trending Punjabi Music Videos",
                            "Top Global Pop Music Videos",
                            "Best Hindi Romantic Videos"
                        )
                        val vids = MusicRepository.fetchMusicVideos(videoPool[cycle % videoPool.size], forceRefresh = forceRefresh)
                        _homeTracks.value = if (forceRefresh) vids.shuffled() else vids
                        if (forceRefresh) _statusBanner.value = "Loaded fresh Music Videos!"
                    }
                }
            } catch (e: Exception) {
                if (_homeTracks.value.isEmpty()) {
                    _statusBanner.value = "Could not load feed: ${e.message ?: "check internet"}"
                }
            } finally {
                _isLoadingHome.value = false
            }
        }
    }

    fun openCollection(collection: MusicCollection) {
        viewModelScope.launch {
            _isLoadingCollection.value = true
            try {
                val tracks = MusicRepository.fetchCollectionTracks(collection.id, collection.type)
                if (tracks.isNotEmpty()) {
                    _activeCollection.value = collection to tracks
                } else {
                    _statusBanner.value = "No tracks found in \"${collection.title}\""
                }
            } catch (e: Exception) {
                _statusBanner.value = "Failed to load playlist: ${e.message}"
            } finally {
                _isLoadingCollection.value = false
            }
        }
    }

    // --- Search (DotMelo 6-source + Linked Accounts + Local + Artists + History) ---
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchFilter(filter: MusicSourceFilter?) {
        _searchFilter.value = filter ?: MusicSourceFilter.ALL
        if (_searchQuery.value.isNotBlank()) {
            performMultiSourceSearch(_searchQuery.value, isLocalOnly = false)
        }
    }

    fun performMultiSourceSearch(query: String = _searchQuery.value, isLocalOnly: Boolean = false, forceFresh: Boolean = false) {
        val clean = query.trim()
        if (clean.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            if (forceFresh) searchRefreshCycle++
            refreshConnectivity()
            MusicLibraryStore.addSearchQuery(appContext, clean)
            _searchHistory.value = MusicLibraryStore.searchHistory.value

            val localMatches = _localTracks.value.filter {
                it.title.contains(clean, ignoreCase = true) || it.artist.contains(clean, ignoreCase = true)
            }
            // Also search inside ALL synced linked-account playlists in Library!
            val linkedPlaylistMatches = _playlists.value
                .filter { it.name.contains("•") }
                .flatMap { it.tracks }
                .filter { it.title.contains(clean, ignoreCase = true) || it.artist.contains(clean, ignoreCase = true) }
                .distinctBy { it.id }

            val initial = (linkedPlaylistMatches + localMatches).distinctBy { it.id }
            if (initial.isNotEmpty()) {
                _searchResults.value = initial
            }
            if (isLocalOnly) {
                _isSearching.value = false
                return@launch
            }
            try {
                val artists = runCatching { MusicRepository.searchArtists(clean, limit = 8) }.getOrDefault(emptyList())
                _searchArtists.value = artists

                val suffixes = listOf("", "hits", "remix", "unplugged", "live")
                val effectiveQuery = if (forceFresh) {
                    val s = suffixes[searchRefreshCycle % suffixes.size]
                    if (s.isNotBlank()) "$clean $s" else clean
                } else clean

                val remote = MusicRepository.searchTracks(effectiveQuery, limit = 28, filter = _searchFilter.value)
                val finalRemote = if (forceFresh) remote.shuffled() else remote
                _searchResults.value = (linkedPlaylistMatches + localMatches + finalRemote).distinctBy { it.id }
                if (forceFresh) _statusBanner.value = "Refreshed search results!"
            } catch (_: Exception) {
                if (_searchResults.value.isEmpty()) {
                    _statusBanner.value = "Search failed"
                }
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun clearSearchHistory() {
        MusicLibraryStore.clearSearchHistory(appContext)
        _searchHistory.value = emptyList()
    }

    // --- Import Link (Spotify / YouTube / JioSaavn via DotMelo engines) ---
    fun importLink(url: String, onSuccessClose: () -> Unit = {}) {
        val trimmed = url.trim()
        if (trimmed.isBlank() || _isImportingLink.value) return
        viewModelScope.launch {
            _isImportingLink.value = true
            try {
                // 1. Spotify Playlist / Track (DotMelo SpotifySource!)
                val spPlId = SpotifySource.extractSpotifyPlaylistId(trimmed)
                if (spPlId != null) {
                    val (_, tracks) = withContext(Dispatchers.IO) { SpotifySource.fetchPlaylistTracks(spPlId) }
                    if (tracks.isNotEmpty()) {
                        val pl = MusicLibraryStore.createPlaylist(appContext, "Spotify Import (${tracks.size})")
                        tracks.forEach { MusicLibraryStore.addTrackToPlaylist(appContext, pl.id, it) }
                        refreshLibrarySnapshots()
                        _statusBanner.value = "Imported ${tracks.size} Spotify tracks!"
                        onSuccessClose()
                        playQueueAndOpenMix(tracks, 0, openMix = true)
                        return@launch
                    }
                }
                val spTrId = SpotifySource.extractSpotifyTrackId(trimmed)
                if (spTrId != null) {
                    val track = withContext(Dispatchers.IO) { SpotifySource.fetchTrackById(spTrId) }
                    if (track != null) {
                        _statusBanner.value = "Imported \"${track.title}\" from Spotify"
                        onSuccessClose()
                        playTrackInMix(track, openMix = true)
                        return@launch
                    }
                }

                // 2. YouTube Link
                val ytId = YouTubeHelper.extractVideoId(trimmed)
                if (ytId != null) {
                    val ytUrl = "https://www.youtube.com/watch?v=$ytId"
                    val results = MusicRepository.searchTracks(ytId, limit = 3, filter = MusicSourceFilter.YOUTUBE)
                    val track = results.firstOrNull() ?: MusicTrack(
                        id = "yt_$ytId",
                        title = "YouTube Track ($ytId)",
                        artist = "YouTube",
                        youtubeUrl = ytUrl,
                        imageUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                        sourceTag = "YT MUSIC"
                    )
                    _statusBanner.value = "Loaded \"${track.title}\""
                    onSuccessClose()
                    playTrackInMix(track, openMix = true)
                    return@launch
                }

                // 3. JioSaavn Link -> Search fallback
                if (trimmed.contains("jiosaavn.com", true) || trimmed.contains("saavn.com", true)) {
                    val slug = trimmed.substringBefore("?").trimEnd('/').substringAfterLast('/').replace('-', ' ')
                    val found = MusicRepository.searchTracks(slug.ifBlank { "hindi hits" }, limit = 10, filter = MusicSourceFilter.JIOSAAVN)
                    if (found.isNotEmpty()) {
                        _statusBanner.value = "Found \"${found.first().title}\" on JioSaavn"
                        onSuccessClose()
                        playQueueAndOpenMix(found, 0, openMix = true)
                        return@launch
                    }
                }

                _statusBanner.value = "Could not import link. Paste a Spotify, YouTube, or JioSaavn URL."
            } catch (e: Exception) {
                _statusBanner.value = e.message ?: "Import failed"
            } finally {
                _isImportingLink.value = false
            }
        }
    }

    // --- Playback Controls ---
    fun playTrackInMix(track: MusicTrack, openMix: Boolean = true) {
        recordingsPlayer.pause()
        _playingRecordingUri.value = null
        val queue = when {
            _isSearchOpen.value && _searchResults.value.any { it.id == track.id } -> _searchResults.value
            _homeTracks.value.any { it.id == track.id } -> _homeTracks.value
            else -> listOf(track)
        }
        val idx = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        MusicPlayerController.playQueue(appContext, queue, idx)
        if (openMix) {
            _isSearchOpen.value = false
            _currentTab.value = AppTab.MIX
        }
    }

    fun playQueueAndOpenMix(tracks: List<MusicTrack>, startIndex: Int, openMix: Boolean = true) {
        if (tracks.isEmpty()) return
        recordingsPlayer.pause()
        _playingRecordingUri.value = null
        MusicPlayerController.playQueue(appContext, tracks, startIndex.coerceIn(0, tracks.lastIndex))
        if (openMix) {
            _isSearchOpen.value = false
            _currentTab.value = AppTab.MIX
        }
    }

    fun togglePlayPause() {
        val st = playbackState.value
        if (st.currentTrack == null) return
        recordingsPlayer.pause()
        _playingRecordingUri.value = null
        MusicPlayerController.togglePlayPause()
    }

    fun toggleFavorite(track: MusicTrack) {
        val wasLiked = playbackState.value.likedIds.contains(track.id)
        MusicPlayerController.toggleLike(appContext, track)
        refreshLibrarySnapshots()
        if (!wasLiked) {
            viewModelScope.launch {
                val msg = CrossPlatformLikeSync.onTrackLiked(appContext, track)
                _statusBanner.value = msg
            }
        } else {
            CrossPlatformLikeSync.onTrackUnliked(appContext, track.id)
        }
    }

    fun setVocalCut(enabled: Boolean) {
        MusicPlayerController.setVocalCutEnabled(enabled)
    }

    fun setPitchSemitones(st: Float) {
        MusicPlayerController.setPitchSemitones(st)
    }

    fun setPlaybackSpeed(speed: Float) {
        MusicPlayerController.setPlaybackSpeed(speed)
    }

    fun setMusicVolume(vol: Float) {
        MusicPlayerController.setMusicVolume(vol)
    }

    fun setStereoWidth(width: Float) {
        val clamped = width.coerceIn(1.0f, 2.0f)
        _stereoWidth.value = clamped
        MusicPlayerController.setStereoWidth(appContext, clamped)
    }

    fun setBassBoost(value: Int) {
        val clamped = value.coerceIn(0, 1000)
        _bassBoost.value = clamped
        MusicThemeManager.setBassBoost(appContext, clamped)
        MusicAudioFx.applySaved(appContext)
    }

    fun setLoudnessBoost(value: Int) {
        val clamped = value.coerceIn(0, 1000)
        _loudnessBoost.value = clamped
        MusicThemeManager.setLoudnessBoost(appContext, clamped)
        MusicAudioFx.applySaved(appContext)
    }

    fun selectEqPreset(presetId: Int) {
        val preset = MusicAudioFx.presets.firstOrNull { it.id == presetId } ?: MusicAudioFx.presets.first()
        _eqPresetId.value = preset.id
        MusicThemeManager.setEqPreset(appContext, preset.id)
        _bassBoost.value = preset.defaultBass
        MusicThemeManager.setBassBoost(appContext, preset.defaultBass)
        MusicAudioFx.applySaved(appContext)
    }

    fun applyAudioVibe(speed: Float, pitch: Float) {
        MusicPlayerController.setPlaybackSpeed(speed, pitch = pitch)
    }

    fun setEndlessSmartQueue(enabled: Boolean) {
        _endlessSmartQueue.value = enabled
        _statusBanner.value = if (enabled) "Endless Smart Queue ON" else "Endless Smart Queue OFF"
    }

    fun applySleepTimerOption(option: String) {
        _sleepTimerOption.value = option
        when (option) {
            "15" -> {
                MusicPlayerController.setSleepTimerMinutes(15)
                _statusBanner.value = "Sleep timer set for 15 min"
            }
            "30" -> {
                MusicPlayerController.setSleepTimerMinutes(30)
                _statusBanner.value = "Sleep timer set for 30 min"
            }
            "60" -> {
                MusicPlayerController.setSleepTimerMinutes(60)
                _statusBanner.value = "Sleep timer set for 60 min"
            }
            "end" -> {
                MusicPlayerController.setSleepAtEndOfCurrentSong(true)
                _statusBanner.value = "Playback will pause after this song"
            }
            else -> {
                MusicPlayerController.setSleepTimerMinutes(0)
                _statusBanner.value = "Sleep timer turned off"
            }
        }
    }

    fun playTrackNext(track: MusicTrack) {
        MusicPlayerController.playNext(appContext, track)
        _statusBanner.value = "\"${track.title}\" will play next"
    }

    fun addTrackToQueue(track: MusicTrack) {
        MusicPlayerController.addToQueue(appContext, track)
        _statusBanner.value = "Added \"${track.title}\" to Play Queue"
    }

    fun shareTrack(context: Context, track: MusicTrack) {
        val link = track.youtubeUrl.ifBlank { track.permaUrl }
        val text = buildString {
            append("${track.title} — ${track.artist}")
            if (link.isNotBlank()) append("\n$link")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, track.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Song"))
    }

    fun markNotInterested(track: MusicTrack) {
        val st = playbackState.value
        val idx = st.queue.indexOfFirst { it.id == track.id }
        if (idx >= 0) {
            if (st.currentTrack?.id == track.id && st.queue.size > 1) {
                MusicPlayerController.skipNext()
            }
            MusicPlayerController.removeFromQueue(idx)
        }
        _homeTracks.value = _homeTracks.value.filterNot { it.id == track.id }
        _statusBanner.value = "Hidden \"${track.title}\" from queue"
    }

    fun setAudioQuality(quality: String) {
        _audioQuality.value = quality
        MusicPlayerController.setAudioQuality(appContext, quality)
        _statusBanner.value = "Audio quality set to ${quality.uppercase()}"
    }

    fun setCrossfadeSec(sec: Int) {
        _crossfadeSec.value = sec
        MusicThemeManager.setCrossfadeSec(appContext, sec)
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        _sponsorBlockEnabled.value = enabled
        MusicThemeManager.setSponsorBlockEnabled(appContext, enabled)
    }

    fun setSleepTimer(minutes: Int) {
        val opt = when (minutes) {
            15 -> "15"
            30 -> "30"
            60 -> "60"
            else -> "off"
        }
        applySleepTimerOption(opt)
    }

    // --- DotMelo Feature Launchers ---
    fun openArtistProfile(context: Context, artist: MusicArtist) {
        ArtistProfileActivity.launch(context, artist)
    }

    fun openArtistByName(context: Context, name: String, imageUrl: String = "") {
        ArtistProfileActivity.launchByName(context, name, imageUrl)
    }

    fun openVideoReels(context: Context, tracks: List<MusicTrack>? = null, startIndex: Int = 0) {
        val st = playbackState.value
        val list = tracks?.takeIf { it.isNotEmpty() }
            ?: st.queue.takeIf { it.isNotEmpty() }
            ?: _homeTracks.value
        if (list.isEmpty()) {
            _statusBanner.value = "No tracks loaded for Video Reels yet"
            return
        }
        val idx = if (tracks == null) st.currentIndex.coerceAtLeast(0) else startIndex
        MusicFlowActivity.launch(context, list, idx)
    }

    fun openFullscreenVideo(context: Context, track: MusicTrack) {
        val st = playbackState.value
        if (track.localUri.isNotBlank()) {
            _statusBanner.value = "HD Video is available for online songs"
            return
        }
        MusicPlayerController.ensureVideoOptions(appContext)
        val intent = MusicVideoLauncher.buildIntent(
            context = context,
            track = track,
            options = st.videoOptions,
            resumePositionMs = st.positionMs,
            allowOnDemandResolve = true
        )
        if (intent != null) {
            MusicPlayerController.pauseForVideoHandoff()
            context.startActivity(intent)
        } else {
            openVideoReels(context, listOf(track), 0)
        }
    }

    fun openAudioFxSheet(context: Context) {
        MusicAudioFx.showSheet(context)
    }

    fun openFullDotMeloPlayer(context: Context) {
        if (playbackState.value.currentTrack == null) {
            _statusBanner.value = "Play a song first"
            return
        }
        context.startActivity(Intent(context, MusicPlayerActivity::class.java))
    }

    fun openClassicDotMeloUi(context: Context) {
        context.startActivity(Intent(context, com.dotmelo.music.ui.MainActivity::class.java))
    }

    fun loadSongDna(track: MusicTrack) {
        viewModelScope.launch {
            _isLoadingSongDna.value = true
            _songDnaInfo.value = null
            try {
                _songDnaInfo.value = SongDnaHelper.fetchSongDna(track)
            } catch (_: Exception) {
                _statusBanner.value = "Could not load Song DNA info"
            } finally {
                _isLoadingSongDna.value = false
            }
        }
    }

    fun showDownloadPicker(context: Context, track: MusicTrack) {
        val target = track.downloadTargetUrl()
        if (target.isBlank() || track.localUri.startsWith("file://", true)) {
            _statusBanner.value = "Track already offline or stream unavailable"
            return
        }
        OfflineDownloadManager.enqueueDownload(
            context = context,
            title = track.title,
            showTitle = track.artist,
            posterUrl = track.imageUrl,
            streamUrl = target,
            referer = "",
            subtitles = emptyList(),
            isShort = false,
            audioUrl = target,
            isAudio = true
        )
        refreshLibrarySnapshots()
        _statusBanner.value = "Downloading \"${track.title}\"..."
    }

    fun deleteOfflineItem(item: OfflineMediaItem) {
        OfflineDownloadManager.cancelOrDelete(appContext, item.id)
        refreshLibrarySnapshots()
        _statusBanner.value = "Removed \"${item.title}\""
    }

    fun exportOfflineItem(item: OfflineMediaItem) {
        val ok = OfflineDownloadManager.exportToPhoneDownloads(appContext, item)
        _statusBanner.value = if (ok) "Exported to Downloads/" else "Export failed"
    }

    fun playOfflineItem(item: OfflineMediaItem) {
        val path = item.localPath.takeIf { it.isNotBlank() } ?: return
        val track = MusicTrack(
            id = "offline_${item.id}",
            title = item.title,
            artist = item.showTitle.ifBlank { "Offline Vault" },
            imageUrl = item.posterUrl,
            localUri = if (path.startsWith("content://") || path.startsWith("file://")) path else "file://$path",
            sourceTag = "OFFLINE"
        )
        playTrackInMix(track, openMix = true)
    }

    // --- Lyrics (DotMelo 5-provider synced lyrics + manual paste) ---
    fun fetchLyricsForCurrentTrack() {
        val track = playbackState.value.currentTrack ?: return
        fetchLyricsForTrack(track, force = true)
    }

    private fun fetchLyricsForTrack(track: MusicTrack, force: Boolean) {
        if (!force && track.id == loadedLyricsTrackId) return
        loadedLyricsTrackId = track.id
        viewModelScope.launch {
            _isFetchingLyrics.value = true
            _lyricsNote.value = "Fetching synced lyrics (5 providers)..."
            try {
                val data: LyricsData = MusicRepository.fetchLyrics(track)
                if (loadedLyricsTrackId != track.id) return@launch
                if (data.syncedLines.isNotEmpty()) {
                    _mixLyrics.value = ParsedLyrics(
                        lines = data.syncedLines.map { LyricLine(it.timeMs, it.text) },
                        isSynced = true
                    )
                    _mixRawLyrics.value = data.syncedLines.joinToString("\n") { it.text }
                    _lyricsNote.value = "Synced lyrics loaded (${data.syncedLines.size} lines)"
                } else if (data.plainLyrics.isNotBlank()) {
                    _mixLyrics.value = LrcParser.parse(data.plainLyrics)
                    _mixRawLyrics.value = data.plainLyrics
                    _lyricsNote.value = "Plain lyrics loaded — use auto-scroll"
                } else {
                    _mixLyrics.value = ParsedLyrics(emptyList(), isSynced = false)
                    _mixRawLyrics.value = ""
                    _lyricsNote.value = "No lyrics found — tap Paste to add your own"
                }
            } catch (_: Exception) {
                _lyricsNote.value = "Lyrics fetch failed — tap Paste"
            } finally {
                _isFetchingLyrics.value = false
            }
        }
    }

    fun saveManualLyrics(rawLyrics: String) {
        _mixRawLyrics.value = rawLyrics
        _mixLyrics.value = LrcParser.parse(rawLyrics)
        _lyricsNote.value = "Saved custom lyrics"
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

    // --- Live Mic Pass-Through (Top bar MIC pill: direct mic input -> speaker output, NO recording) ---
    fun toggleRecordingOrMicFromTopBar(onNeedPermission: (() -> Unit) -> Unit) {
        if (liveMic.isActive.value) {
            liveMic.stop()
            _statusBanner.value = "Live Mic OFF"
        } else {
            onNeedPermission {
                if (recorderMixer.isRecording.value) {
                    recorderMixer.stopRecording()
                }
                liveMic.start { err ->
                    viewModelScope.launch {
                        _statusBanner.value = "Live Mic error: $err"
                    }
                }
                _statusBanner.value = "Live Mic ON — direct speaker output"
            }
        }
    }

    fun startMixOrSoloRecording() {
        if (recorderMixer.isRecording.value) return
        val track = playbackState.value.currentTrack
        val titleHint = track?.title ?: "KaraokeMix"
        refreshEarphoneStatus()
        recorderMixer.startRecording(
            titleHint = titleHint,
            musicTapBuffer = if (track != null) MusicPlayerController.musicPcmTapBuffer else null,
            musicVolumeProvider = { MusicPlayerController.musicVolume.value },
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

    // --- Library & Playlists & Local Scan ---
    fun selectLibrarySection(section: LibrarySection?) {
        _selectedLibrarySection.value = section
        if (section != LibrarySection.PLAYLISTS) _selectedPlaylistId.value = null
        refreshLibrarySnapshots()
        if (section == LibrarySection.DOWNLOADED) refreshRecordings()
    }

    fun selectPlaylist(playlistId: String?) {
        _selectedPlaylistId.value = playlistId
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        MusicLibraryStore.createPlaylist(appContext, name.trim())
        refreshLibrarySnapshots()
        _statusBanner.value = "Created playlist \"$name\""
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        if (newName.isBlank()) return
        MusicLibraryStore.renamePlaylist(appContext, playlistId, newName.trim())
        refreshLibrarySnapshots()
    }

    fun deletePlaylist(playlistId: String) {
        if (_selectedPlaylistId.value == playlistId) _selectedPlaylistId.value = null
        MusicLibraryStore.deletePlaylist(appContext, playlistId)
        refreshLibrarySnapshots()
    }

    fun addTrackToPlaylist(playlistId: String, track: MusicTrack) {
        MusicLibraryStore.addTrackToPlaylist(appContext, playlistId, track)
        refreshLibrarySnapshots()
        _statusBanner.value = "Added \"${track.title}\" to playlist"
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        MusicLibraryStore.removeTrackFromPlaylist(appContext, playlistId, trackId)
        refreshLibrarySnapshots()
    }

    fun importLocalAudioUris(uris: List<Uri>, openFirstInMix: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            if (openFirstInMix) {
                recordingsPlayer.pause()
                _playingRecordingUri.value = null
                MusicPlayerController.playLocalAudioUri(appContext, uris.first())
                _currentTab.value = AppTab.MIX
            }
            val added = uris.mapIndexed { idx, uri ->
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Local Track ${idx + 1}"
                MusicTrack(
                    id = "local_${uri.toString().hashCode()}",
                    title = name,
                    artist = "Local Audio",
                    localUri = uri.toString(),
                    sourceTag = "LOCAL"
                )
            }
            _localTracks.value = (added + _localTracks.value).distinctBy { it.id }
            _statusBanner.value = "Added ${added.size} local track(s)"
        }
    }

    fun scanDeviceAudio() {
        if (_isScanningDevice.value) return
        viewModelScope.launch {
            _isScanningDevice.value = true
            try {
                val found = withContext(Dispatchers.IO) {
                    val out = mutableListOf<MusicTrack>()
                    val proj = arrayOf(
                        MediaStore.Audio.Media._ID,
                        MediaStore.Audio.Media.TITLE,
                        MediaStore.Audio.Media.ARTIST,
                        MediaStore.Audio.Media.ALBUM,
                        MediaStore.Audio.Media.DURATION,
                        MediaStore.Audio.Media.DISPLAY_NAME
                    )
                    runCatching {
                        appContext.contentResolver.query(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            proj,
                            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                            null,
                            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                        )?.use { c ->
                            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                            val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                            while (c.moveToNext()) {
                                val disp = c.getString(nameCol).orEmpty()
                                if (disp.endsWith(".m4a", true) && disp.startsWith("Karaoke_", true)) continue
                                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)).toString()
                                val title = c.getString(titleCol).orEmpty().ifBlank { disp.substringBeforeLast('.') }
                                val artist = c.getString(artistCol).orEmpty().takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                                out.add(
                                    MusicTrack(
                                        id = "local_${uri.hashCode()}",
                                        title = title,
                                        artist = artist,
                                        album = c.getString(albumCol).orEmpty(),
                                        durationSec = (c.getLong(durCol) / 1000L).toInt().coerceAtLeast(0),
                                        localUri = uri,
                                        sourceTag = "LOCAL"
                                    )
                                )
                            }
                        }
                    }
                    out
                }
                _localTracks.value = (found + _localTracks.value).distinctBy { it.id }
                _statusBanner.value = if (found.isNotEmpty()) "Found ${found.size} local audio track(s)" else "No new local audio tracks found"
            } finally {
                _isScanningDevice.value = false
            }
        }
    }

    // --- Saved Karaoke Recordings ---
    fun refreshRecordings() {
        viewModelScope.launch {
            _recordings.value = recordingsRepository.loadRecordings()
        }
    }

    fun togglePlayRecording(recording: SavedRecording) {
        if (playbackState.value.isPlaying) {
            MusicPlayerController.togglePlayPause()
        }
        if (_playingRecordingUri.value == recording.uri) {
            if (recordingsPlayer.isPlaying) recordingsPlayer.pause() else recordingsPlayer.play()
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

    private fun interleaveTracks(vararg lists: List<MusicTrack>): List<MusicTrack> {
        val out = mutableListOf<MusicTrack>()
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (l in lists) {
                if (i < l.size) out.add(l[i])
            }
        }
        return out.distinctBy { "${it.title.lowercase()}|${it.artist.substringBefore(",").lowercase()}" }
    }

    override fun onCleared() {
        super.onCleared()
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        liveMic.stop()
        recorderMixer.stopRecording()
        recordingsPlayer.release()
    }
}
