package com.mykaraoke.app

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.mykaraoke.app.data.db.KaraokeDatabase
import com.mykaraoke.app.data.repository.KaraokeRepository
import com.mykaraoke.app.data.repository.RecordingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class FullEndToEndTest {

    @get:Rule(order = 0)
    val permissionRule: GrantPermissionRule = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        GrantPermissionRule.grant(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_MEDIA_AUDIO
        )
    } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
        GrantPermissionRule.grant(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
    } else {
        GrantPermissionRule.grant(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var context: Context
    private lateinit var testWavFile: File
    private var importedTestSongId: Long? = null

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        testWavFile = File(context.cacheDir, "E2E_Studio_Test_Track.wav")
        generateStereoWav(testWavFile, durationSeconds = 15)
    }

    @After
    fun tearDown() {
        if (::testWavFile.isInitialized && testWavFile.exists()) {
            testWavFile.delete()
        }
        runBlocking {
            val db = KaraokeDatabase.getInstance(context)
            importedTestSongId?.let { db.songDao().deleteById(it) }
            val recRepo = RecordingsRepository(context)
            recRepo.loadRecordings()
                .filter {
                    it.title.contains("E2E", ignoreCase = true) ||
                        it.fileName.contains("E2E", ignoreCase = true)
                }
                .forEach { recRepo.deleteRecording(it) }
        }
    }

    @Test
    fun fullEndToEndRestoredUi_homeSearchImportMixAndLibrary() {
        // =========================================================================
        // 1. TOP BAR, HOME CHIPS, IMPORT LINK CARD, MINI-PLAYER & FLOATING NAV
        // =========================================================================
        composeRule.onNodeWithText("myKaraoke").assertIsDisplayed()
        composeRule.onNodeWithTag("top_mic_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("top_settings_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("floating_search_btn").assertIsDisplayed()

        // Filter chips: All, Mood, Karaoke
        composeRule.onNodeWithText("All").assertIsDisplayed()
        composeRule.onNodeWithText("Mood").performClick()
        composeRule.onNodeWithText("Karaoke").performClick()
        composeRule.onNodeWithText("All").performClick()

        // Import Link card (Spotify • YouTube • JioSaavn) + IMPORT button
        composeRule.onNodeWithText("Import Link").assertIsDisplayed()
        composeRule.onNodeWithText("Spotify • YouTube • JioSaavn").assertIsDisplayed()
        composeRule.onNodeWithTag("home_import_btn").performClick()

        composeRule.onNodeWithTag("import_link_input")
            .performTextInput("https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT")
        composeRule.onNodeWithTag("dialog_import_confirm_btn").performClick()

        composeRule.waitUntil(timeoutMillis = 20_000L) {
            composeRule.onAllNodesWithText("Import Link").fetchSemanticsNodes().size <= 1 ||
                composeRule.onAllNodes(hasText("Cancel") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodes(hasText("Cancel") and isEnabled()).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNode(hasText("Cancel") and isEnabled()).performClick()
        }
        try {
            Espresso.closeSoftKeyboard()
        } catch (_: Exception) {
        }
        composeRule.waitForIdle()

        // =========================================================================
        // 2. CIRCULAR SEARCH BUTTON (MULTI-SOURCE SEARCH)
        // =========================================================================
        composeRule.onNodeWithTag("floating_search_btn").performClick()
        composeRule.onNodeWithText("Search All Music Libraries").assertIsDisplayed()

        // Import local 15s stereo WAV test song into Room DB so Local search also finds it
        runBlocking {
            val repo = KaraokeRepository(context)
            val ids = repo.importLocalAudioUris(listOf(Uri.fromFile(testWavFile)))
            importedTestSongId = ids.firstOrNull()
            assertTrue("Test WAV song should be imported into Room DB", importedTestSongId != null)
        }

        composeRule.onNodeWithTag("multi_search_input").performTextInput("E2E_Studio_Test_Track")
        composeRule.onNodeWithTag("multi_search_go_btn").performClick()
        try {
            Espresso.closeSoftKeyboard()
        } catch (_: Exception) {
        }
        composeRule.waitUntil(timeoutMillis = 12_000L) {
            composeRule.onAllNodesWithText("E2E_Studio_Test_Track").fetchSemanticsNodes().size >= 2
        }
        // Filter to Local chip to select the exact generated WAV track deterministically
        composeRule.onNodeWithText("Local").performClick()
        composeRule.waitUntil(timeoutMillis = 4_000L) {
            composeRule.onAllNodesWithTag("search_result_row").fetchSemanticsNodes().isNotEmpty()
        }
        // Tapping song opens it in Mix & updates persistent mini-player
        composeRule.onAllNodesWithTag("search_result_row").onFirst().performClick()

        // =========================================================================
        // 3. MIX SCREEN (VOCAL CUT, PITCH/SPEED, LRC, LIVE AAC .M4A RECORDING)
        // =========================================================================
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Vocal Remover (Vocal Cut)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()

        composeRule.onNodeWithTag("vocal_cut_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vocal_cut_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vocal_cut_switch").performScrollTo().performClick()

        composeRule.onNodeWithTag("pitch_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        composeRule.onNodeWithTag("speed_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1.10f) }
        composeRule.onNodeWithTag("music_vol_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.75f) }
        composeRule.onNodeWithTag("mic_gain_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1.5f) }
        composeRule.onNodeWithTag("echo_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.35f) }

        // Paste synced .lrc lyrics
        composeRule.onNodeWithText("Paste").performClick()
        composeRule.onNodeWithTag("paste_lyrics_input")
            .performTextInput("[00:01.00] Line one\n[00:02.00] Line two")
        composeRule.onNodeWithText("Save").performClick()
        try {
            Espresso.closeSoftKeyboard()
        } catch (_: Exception) {
        }
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Line one").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("lyrics_list").performScrollToNode(hasText("Line one"))
        composeRule.onNodeWithText("Line one").assertIsDisplayed()

        // Record & Mix (.m4a)
        val recBtn = composeRule.onNodeWithTag("record_mix_btn")
        recBtn.performScrollTo()
        composeRule.waitForIdle()
        recBtn.assertIsEnabled()
        recBtn.assertIsDisplayed()
        recBtn.performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodes(hasText("Stop & Save", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        Thread.sleep(3200L)
        composeRule.onNodeWithTag("record_mix_btn").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 8_000L) {
            composeRule.onAllNodes(hasText("Record & Mix", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }

        val recordingsRepo = RecordingsRepository(context)
        var savedRecordings = runBlocking { recordingsRepo.loadRecordings() }
        var createdRec = savedRecordings.firstOrNull {
            it.fileName.contains("E2E_Studio_Test_Track", ignoreCase = true)
        }
        if (createdRec == null) {
            Thread.sleep(800L)
            savedRecordings = runBlocking { recordingsRepo.loadRecordings() }
            createdRec = savedRecordings.firstOrNull {
                it.fileName.contains("E2E_Studio_Test_Track", ignoreCase = true)
            }
        }
        assertTrue(
            "Expected a non-empty .m4a recording in Music/MyKaraoke/",
            createdRec != null && createdRec.sizeBytes > 0L
        )

        // =========================================================================
        // 4. LIBRARY TAB (2x2 GRID CARDS + DOWNLOADED RECORDINGS PLAY/RENAME/DELETE)
        // =========================================================================
        composeRule.onNodeWithText("Library").performClick()
        composeRule.onNodeWithTag("grid_favorites").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_recent").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_downloaded").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_playlists").assertIsDisplayed()

        composeRule.onNodeWithTag("grid_downloaded").performClick()
        composeRule.onNodeWithText("Refresh").performClick()

        val targetTitle = createdRec!!.title
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(targetTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(targetTitle).assertIsDisplayed()

        composeRule.onAllNodesWithContentDescription("Play/Pause").onFirst().performClick()
        Thread.sleep(700L)
        composeRule.onAllNodesWithContentDescription("Play/Pause").onFirst().performClick()

        composeRule.onAllNodesWithContentDescription("Rename").onFirst().performClick()
        composeRule.onNodeWithTag("rename_recording_input").performTextClearance()
        composeRule.onNodeWithTag("rename_recording_input").performTextInput("E2E_Verified_Mix")
        composeRule.onNode(hasText("Rename") and hasClickAction()).performClick()
        try {
            Espresso.closeSoftKeyboard()
        } catch (_: Exception) {
        }
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("E2E_Verified_Mix").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("E2E_Verified_Mix").assertIsDisplayed()

        composeRule.onAllNodesWithContentDescription("Delete").onFirst().performClick()
        composeRule.onNode(hasText("Delete") and hasClickAction()).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("E2E_Verified_Mix").fetchSemanticsNodes().isEmpty()
        }
    }

    private fun generateStereoWav(outFile: File, durationSeconds: Int) {
        val sampleRate = 44100
        val channels = 2
        val bitsPerSample = 16
        val totalFrames = sampleRate * durationSeconds
        val dataBytes = totalFrames * channels * (bitsPerSample / 8)
        val totalFileSize = 36 + dataBytes

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalFileSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * channels * (bitsPerSample / 8))
            putShort((channels * (bitsPerSample / 8)).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }

        FileOutputStream(outFile).use { fos ->
            fos.write(header.array())
            val chunkFrames = 2048
            val pcmBuf = ByteBuffer.allocate(chunkFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
            var frameIdx = 0
            while (frameIdx < totalFrames) {
                pcmBuf.clear()
                val count = minOf(chunkFrames, totalFrames - frameIdx)
                for (i in 0 until count) {
                    val t = (frameIdx + i).toDouble() / sampleRate
                    val centerVocal = sin(2.0 * PI * 440.0 * t) * 7000.0
                    val stereoSide = sin(2.0 * PI * 660.0 * t) * 5000.0
                    val left = (centerVocal + stereoSide).toInt().coerceIn(-32768, 32767).toShort()
                    val right = (centerVocal - stereoSide).toInt().coerceIn(-32768, 32767).toShort()
                    pcmBuf.putShort(left)
                    pcmBuf.putShort(right)
                }
                fos.write(pcmBuf.array(), 0, count * 4)
                frameIdx += count
            }
        }
    }
}
