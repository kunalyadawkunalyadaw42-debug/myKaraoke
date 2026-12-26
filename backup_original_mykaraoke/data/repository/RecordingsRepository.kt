package com.mykaraoke.app.data.repository

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SavedRecording(
    val id: Long,
    val title: String,
    val fileName: String,
    val uri: Uri,
    val filePath: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateModifiedSec: Long
)

class RecordingsRepository(private val context: Context) {

    suspend fun loadRecordings(): List<SavedRecording> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            queryMediaStoreRecordings()
        } else {
            queryLegacyDirectoryRecordings()
        }
    }

    private fun queryMediaStoreRecordings(): List<SavedRecording> {
        val list = mutableListOf<SavedRecording>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.RELATIVE_PATH
        )
        val selection = "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%MyKaraoke%")
        val sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val title = cursor.getString(titleCol).orEmpty()
                        .ifBlank { displayName.substringBeforeLast('.') }
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val durationMs = cursor.getLong(durCol).let { dur ->
                        if (dur > 0) dur else readDurationFallback(uri)
                    }
                    list.add(
                        SavedRecording(
                            id = id,
                            title = title,
                            fileName = displayName,
                            uri = uri,
                            filePath = null,
                            durationMs = durationMs,
                            sizeBytes = cursor.getLong(sizeCol),
                            dateModifiedSec = cursor.getLong(dateCol)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    @Suppress("DEPRECATION")
    private fun queryLegacyDirectoryRecordings(): List<SavedRecording> {
        val musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        val folder = File(musicDir, "MyKaraoke")
        if (!folder.exists() || !folder.isDirectory) return emptyList()

        val files = folder.listFiles { file ->
            file.isFile && (file.extension.equals("m4a", true) ||
                file.extension.equals("aac", true) ||
                file.extension.equals("wav", true))
        }?.sortedByDescending { it.lastModified() } ?: return emptyList()

        return files.mapIndexed { idx, file ->
            val uri = Uri.fromFile(file)
            SavedRecording(
                id = file.absolutePath.hashCode().toLong() + idx,
                title = file.nameWithoutExtension,
                fileName = file.name,
                uri = uri,
                filePath = file.absolutePath,
                durationMs = readDurationFallback(uri),
                sizeBytes = file.length(),
                dateModifiedSec = file.lastModified() / 1000L
            )
        }
    }

    suspend fun renameRecording(recording: SavedRecording, newTitle: String): Boolean =
        withContext(Dispatchers.IO) {
            val sanitized = newTitle.replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim()
            if (sanitized.isBlank()) return@withContext false
            val ext = recording.fileName.substringAfterLast('.', "m4a")
            val newFileName = "$sanitized.$ext"

            return@withContext try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && recording.filePath == null) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, newFileName)
                        put(MediaStore.Audio.Media.TITLE, sanitized)
                    }
                    context.contentResolver.update(recording.uri, values, null, null) > 0
                } else if (recording.filePath != null) {
                    val oldFile = File(recording.filePath)
                    val target = File(oldFile.parentFile, newFileName)
                    oldFile.renameTo(target)
                } else {
                    false
                }
            } catch (_: Exception) {
                false
            }
        }

    suspend fun deleteRecording(recording: SavedRecording): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && recording.filePath == null) {
                context.contentResolver.delete(recording.uri, null, null) > 0
            } else if (recording.filePath != null) {
                File(recording.filePath).delete()
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun buildShareIntent(recording: SavedRecording): Intent {
        val shareUri = if (recording.filePath != null) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(recording.filePath)
            )
        } else {
            recording.uri
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "audio/mp4"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, recording.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun readDurationFallback(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
