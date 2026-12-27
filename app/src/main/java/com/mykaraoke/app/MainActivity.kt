package com.mykaraoke.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mykaraoke.app.ui.AppTab
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.AddToPlaylistDialog
import com.mykaraoke.app.ui.components.CollectionTracksDialog
import com.mykaraoke.app.ui.components.FloatingBottomNavBar
import com.mykaraoke.app.ui.components.ImportLinkDialog
import com.mykaraoke.app.ui.components.LinkedAccountsDialog
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.MyKaraokeTopBar
import com.mykaraoke.app.ui.components.PersistentMiniPlayerBar
import com.mykaraoke.app.ui.components.SettingsDialog
import com.mykaraoke.app.ui.components.SongDnaDialog
import com.mykaraoke.app.ui.screens.HomeScreen
import com.mykaraoke.app.ui.screens.LibraryScreen
import com.mykaraoke.app.ui.screens.MixScreen
import com.mykaraoke.app.ui.screens.SearchScreen
import com.mykaraoke.app.ui.theme.MyKaraokeTheme

class MainActivity : ComponentActivity() {

    private var sharedTextState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            MyKaraokeTheme {
                MyKaraokeApp(
                    sharedText = sharedTextState.value,
                    onConsumeSharedText = { sharedTextState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!text.isNullOrBlank()) {
                sharedTextState.value = text
            }
        }
    }
}

@Composable
private fun MyKaraokeApp(
    sharedText: String?,
    onConsumeSharedText: () -> Unit,
    viewModel: KaraokeViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentTab by viewModel.currentTab.collectAsState()
    val isSearchOpen by viewModel.isSearchOpen.collectAsState()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsState()
    val isLinkedAccountsOpen by viewModel.isLinkedAccountsOpen.collectAsState()
    val linkedAccounts by viewModel.linkedAccounts.collectAsState()
    val syncToFavorites by viewModel.syncToFavorites.collectAsState()
    val syncingSources by viewModel.syncingSources.collectAsState()
    val tasteArtists by viewModel.tasteArtists.collectAsState()
    val isImportSheetOpen by viewModel.isImportSheetOpen.collectAsState()
    val isImportingLink by viewModel.isImportingLink.collectAsState()
    val isConnected by viewModel.isConnected.collectAsState()
    val isLiveMicOn by viewModel.liveMic.isActive.collectAsState()
    val recordingDurationMs by viewModel.recorderMixer.recordingDurationMs.collectAsState()

    val playback by viewModel.playbackState.collectAsState()
    val currentTrack = playback.currentTrack
    val activeCollection by viewModel.activeCollection.collectAsState()
    val isLoadingCollection by viewModel.isLoadingCollection.collectAsState()
    val songDnaInfo by viewModel.songDnaInfo.collectAsState()
    val isLoadingSongDna by viewModel.isLoadingSongDna.collectAsState()
    val addToPlaylistTrack by viewModel.addToPlaylistTrack.collectAsState()
    val playlists by viewModel.playlists.collectAsState()

    val audioQuality by viewModel.audioQuality.collectAsState()
    val crossfadeSec by viewModel.crossfadeSec.collectAsState()
    val sponsorBlockEnabled by viewModel.sponsorBlockEnabled.collectAsState()

    val statusBanner by viewModel.statusBanner.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val audioPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            results[Manifest.permission.READ_MEDIA_AUDIO] == true
        } else {
            results[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        if (granted) viewModel.scanDeviceAudio()
        else viewModel.showBanner("Audio storage permission denied. Use Pick Audio instead.")
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == true) pendingMicAction?.invoke()
        else viewModel.showBanner("Microphone permission is required to record vocals.")
        pendingMicAction = null
    }

    val multiAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importLocalAudioUris(uris, openFirstInMix = false)
    }

    val singleMixAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importLocalAudioUris(listOf(uri), openFirstInMix = true)
    }

    LaunchedEffect(sharedText) {
        val text = sharedText ?: return@LaunchedEffect
        viewModel.importLink(text)
        onConsumeSharedText()
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusBanner()
    }

    val requestMicAndRun: (() -> Unit) -> Unit = { action ->
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val needsWrite = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (hasMic && !needsWrite) {
            action()
        } else {
            pendingMicAction = action
            val req = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }.toTypedArray()
            micPermissionLauncher.launch(req)
        }
    }

    val requestScanAudio: () -> Unit = {
        val hasRead = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        if (hasRead) viewModel.scanDeviceAudio()
        else audioPermissionLauncher.launch(audioPermissions)
    }

    Scaffold(
        containerColor = MyKaraokeColors.BgDark,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            MyKaraokeTopBar(
                isConnected = isConnected,
                isMicOn = isLiveMicOn,
                recordingDurationMs = 0L,
                onToggleMic = { viewModel.toggleRecordingOrMicFromTopBar(requestMicAndRun) },
                onOpenSettings = viewModel::openSettings
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MyKaraokeColors.BgDark)
            ) {
                if (isSearchOpen || currentTab != AppTab.MIX) {
                    PersistentMiniPlayerBar(
                        currentTrack = currentTrack,
                        isPlaying = playback.isPlaying,
                        isBuffering = playback.isBuffering,
                        isLiked = currentTrack != null && playback.likedIds.contains(currentTrack.id),
                        onOpenMix = { viewModel.selectTab(AppTab.MIX) },
                        onToggleFavorite = { currentTrack?.let { viewModel.toggleFavorite(it) } },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
                FloatingBottomNavBar(
                    currentTab = currentTab,
                    isSearchOpen = isSearchOpen,
                    onSelectTab = viewModel::selectTab,
                    onOpenSearch = viewModel::openSearch
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isSearchOpen) {
                SearchScreen(viewModel = viewModel)
            } else {
                when (currentTab) {
                    AppTab.HOME -> HomeScreen(viewModel = viewModel, onOpenImportDialog = viewModel::openImportSheet)
                    AppTab.MIX -> MixScreen(
                        viewModel = viewModel,
                        onPickLocalTrack = { singleMixAudioPicker.launch(arrayOf("audio/mpeg", "audio/mp4", "audio/wav", "audio/x-wav", "audio/*")) },
                        onRequestMicRecording = requestMicAndRun
                    )
                    AppTab.LIBRARY -> LibraryScreen(
                        viewModel = viewModel,
                        onPickLocalAudioFiles = { multiAudioPicker.launch(arrayOf("audio/mpeg", "audio/mp4", "audio/wav", "audio/x-wav", "audio/*")) },
                        onRequestScanAudio = requestScanAudio
                    )
                }
            }
        }
    }

    if (isImportSheetOpen) {
        ImportLinkDialog(
            isImporting = isImportingLink,
            onDismiss = { if (!isImportingLink) viewModel.closeImportSheet() },
            onImport = { link -> viewModel.importLink(link) { viewModel.closeImportSheet() } }
        )
    }

    if (isSettingsOpen) {
        SettingsDialog(
            audioQuality = audioQuality,
            crossfadeSec = crossfadeSec,
            sponsorBlockEnabled = sponsorBlockEnabled,
            linkedAccountsCount = linkedAccounts.values.count { it.isConnected },
            onOpenLinkedAccounts = viewModel::openLinkedAccounts,
            onSelectQuality = viewModel::setAudioQuality,
            onSelectCrossfade = viewModel::setCrossfadeSec,
            onToggleSponsorBlock = viewModel::setSponsorBlockEnabled,
            onOpenAudioFx = { viewModel.openAudioFxSheet(context) },
            onOpenFullDotMeloPlayer = { viewModel.openFullDotMeloPlayer(context) },
            onOpenClassicDotMeloUi = { viewModel.openClassicDotMeloUi(context) },
            onScanLocalAudio = requestScanAudio,
            onPickLocalAudio = { multiAudioPicker.launch(arrayOf("audio/mpeg", "audio/mp4", "audio/wav", "audio/x-wav", "audio/*")) },
            onDismiss = viewModel::closeSettings
        )
    }

    if (isLinkedAccountsOpen) {
        LinkedAccountsDialog(
            accounts = linkedAccounts,
            tasteArtists = tasteArtists,
            syncToFavorites = syncToFavorites,
            syncingSources = syncingSources,
            onToggleSyncToFavorites = viewModel::setSyncToFavorites,
            onSaveInput = viewModel::saveLinkedAccountInput,
            onWebLoginCompleted = { src, signedIn, links, titles ->
                viewModel.onWebLoginCompleted(src, signedIn, links, titles)
            },
            onSyncSource = viewModel::syncLinkedSource,
            onSyncAll = viewModel::syncAllLinkedAccounts,
            onDisconnectSource = viewModel::disconnectLinkedSource,
            onDismiss = viewModel::closeLinkedAccounts
        )
    }

    activeCollection?.let { (collection, tracks) ->
        CollectionTracksDialog(
            collection = collection,
            tracks = tracks,
            likedIds = playback.likedIds,
            onDismiss = viewModel::dismissCollectionSheet,
            onPlayAll = {
                viewModel.dismissCollectionSheet()
                viewModel.playQueueAndOpenMix(tracks, 0, openMix = true)
            },
            onSelectTrack = { idx ->
                viewModel.dismissCollectionSheet()
                viewModel.playQueueAndOpenMix(tracks, idx, openMix = true)
            },
            onToggleFavorite = viewModel::toggleFavorite
        )
    }

    if (isLoadingCollection || isLoadingSongDna) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = MyKaraokeColors.CardDark,
            text = {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MyKaraokeColors.NeonGreen)
                        Text(if (isLoadingSongDna) "Loading Song DNA..." else "Loading playlist...", color = Color.White, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            },
            confirmButton = {}
        )
    }

    songDnaInfo?.let { info ->
        SongDnaDialog(
            info = info,
            onDismiss = viewModel::dismissSongDna,
            onOpenArtist = {
                viewModel.dismissSongDna()
                viewModel.openArtistByName(context, info.artistName, info.artistAvatarUrl)
            }
        )
    }

    addToPlaylistTrack?.let { tr ->
        AddToPlaylistDialog(
            track = tr,
            playlists = playlists,
            onDismiss = viewModel::dismissAddToPlaylist,
            onSelectPlaylist = { plId ->
                viewModel.addTrackToPlaylist(plId, tr)
                viewModel.dismissAddToPlaylist()
            },
            onCreateAndAdd = { name ->
                viewModel.createPlaylist(name)
                val pl = viewModel.playlists.value.firstOrNull { it.name == name }
                if (pl != null) viewModel.addTrackToPlaylist(pl.id, tr)
                viewModel.dismissAddToPlaylist()
            }
        )
    }
}
