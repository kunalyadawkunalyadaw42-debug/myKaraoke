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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mykaraoke.app.ui.AppTab
import com.mykaraoke.app.ui.KaraokeViewModel
import com.mykaraoke.app.ui.components.FloatingBottomNavBar
import com.mykaraoke.app.ui.components.ImportLinkDialog
import com.mykaraoke.app.ui.components.MyKaraokeColors
import com.mykaraoke.app.ui.components.MyKaraokeTopBar
import com.mykaraoke.app.ui.components.PersistentMiniPlayerBar
import com.mykaraoke.app.ui.components.SettingsDialog
import com.mykaraoke.app.ui.components.YouTubeLoginDialog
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
    val isImportSheetOpen by viewModel.isImportSheetOpen.collectAsState()
    val isImportingLink by viewModel.isImportingLink.collectAsState()
    val playerStyle by viewModel.playerStyle.collectAsState()
    val ytLoggedIn by viewModel.ytLoggedIn.collectAsState()
    val isYouTubeLoginOpen by viewModel.isYouTubeLoginOpen.collectAsState()
    val isConnected by viewModel.isConnected.collectAsState()
    val isMicRecording by viewModel.recorderMixer.isRecording.collectAsState()
    val recordingDurationMs by viewModel.recorderMixer.recordingDurationMs.collectAsState()

    val currentTrack by viewModel.currentTrack.collectAsState()
    val isExoPlaying by viewModel.studioPlayer.isPlaying.collectAsState()
    val isYtPlaying by viewModel.ytIsPlaying.collectAsState()
    val isResolvingTrack by viewModel.isResolvingTrack.collectAsState()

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
        val readGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            results[Manifest.permission.READ_MEDIA_AUDIO] == true
        } else {
            results[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        if (readGranted) {
            viewModel.scanDeviceAudio()
        } else {
            viewModel.showBanner("Audio storage permission denied. Use Pick Audio instead.")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted) {
            pendingMicAction?.invoke()
        } else {
            viewModel.showBanner("Microphone permission is required to record vocals.")
        }
        pendingMicAction = null
    }

    val multiAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importLocalAudioUris(uris, openFirstInMix = false)
        }
    }

    val singleMixAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalAudioUris(listOf(uri), openFirstInMix = true)
        }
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
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val needsLegacyWrite = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED

        if (hasMic && !needsLegacyWrite) {
            action()
        } else {
            pendingMicAction = action
            val req = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }.toTypedArray()
            micPermissionLauncher.launch(req)
        }
    }

    val requestScanAudio: () -> Unit = {
        val hasRead = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
        if (hasRead) {
            viewModel.scanDeviceAudio()
        } else {
            audioPermissionLauncher.launch(audioPermissions)
        }
    }

    Scaffold(
        containerColor = MyKaraokeColors.BgDark,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            MyKaraokeTopBar(
                isConnected = isConnected,
                isMicOn = isMicRecording,
                recordingDurationMs = recordingDurationMs,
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
                PersistentMiniPlayerBar(
                    currentTrack = currentTrack,
                    isPlaying = if (currentTrack?.streamUrl?.isNotBlank() == true) isExoPlaying else isYtPlaying,
                    isResolving = isResolvingTrack,
                    onOpenMix = { viewModel.selectTab(AppTab.MIX) },
                    onToggleFavorite = {
                        currentTrack?.let { viewModel.toggleTrackFavorite(it) }
                    },
                    onTogglePlayPause = viewModel::toggleMiniPlayerPlayPause,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )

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
                    AppTab.HOME -> HomeScreen(
                        viewModel = viewModel,
                        onOpenImportDialog = viewModel::openImportSheet
                    )
                    AppTab.MIX -> MixScreen(
                        viewModel = viewModel,
                        onPickLocalTrack = {
                            singleMixAudioPicker.launch(arrayOf("audio/mpeg", "audio/mp4", "audio/wav", "audio/x-wav", "audio/*"))
                        },
                        onRequestMicRecording = requestMicAndRun
                    )
                    AppTab.LIBRARY -> LibraryScreen(
                        viewModel = viewModel,
                        onPickLocalAudioFiles = {
                            multiAudioPicker.launch(arrayOf("audio/mpeg", "audio/mp4", "audio/wav", "audio/x-wav", "audio/*"))
                        },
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
            onImport = { link ->
                viewModel.importLink(link) {
                    viewModel.closeImportSheet()
                }
            }
        )
    }

    if (isSettingsOpen) {
        SettingsDialog(
            playerStyle = playerStyle,
            onSelectPlayerStyle = viewModel::setPlayerStyle,
            ytLoggedIn = ytLoggedIn,
            onOpenYouTubeLogin = viewModel::openYouTubeLogin,
            onSignOutYouTube = viewModel::signOutYouTube,
            onScanLocalAudio = requestScanAudio,
            onPickLocalAudio = {
                multiAudioPicker.launch(arrayOf("audio/mpeg", "audio/mp4", "audio/wav", "audio/x-wav", "audio/*"))
            },
            onDismiss = viewModel::closeSettings
        )
    }

    if (isYouTubeLoginOpen) {
        YouTubeLoginDialog(
            onSaveCookie = viewModel::saveYouTubeCookie,
            onDismiss = viewModel::closeYouTubeLogin
        )
    }
}
