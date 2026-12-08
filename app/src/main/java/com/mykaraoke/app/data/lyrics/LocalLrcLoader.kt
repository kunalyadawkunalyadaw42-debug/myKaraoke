package com.mykaraoke.app.data.lyrics

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class LocalLrcResult(
    val content: String,
    val pathOrUri: String
)

object LocalLrcLoader {

    suspend fun findMatchingLrc(context: Context, audioUriString: String): LocalLrcResult? =
        withContext(Dispatchers.IO) {
            if (audioUriString.isBlank()) return@withContext null
            val uri = Uri.parse(audioUriString)

            // 1. Direct file URI or filesystem path
            if (uri.scheme == "file" || uri.scheme == null) {
                val path = uri.path ?: return@withContext null
                val audioFile = File(path)
                val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
                if (lrcFile.exists() && lrcFile.canRead()) {
                    return@withContext LocalLrcResult(
                        content = lrcFile.readText(Charsets.UTF_8),
                        pathOrUri = lrcFile.absolutePath
                    )
                }
            }

            // 2. Content URI -> resolve display name and look up sibling .lrc via MediaStore or file path
            val displayName = resolveDisplayName(context, uri) ?: return@withContext null
            val baseName = displayName.substringBeforeLast('.')
            if (baseName.isBlank()) return@withContext null

            val directPath = resolveFilePathFromUri(context, uri)
            if (directPath != null) {
                val audioFile = File(directPath)
                val lrcFile = File(audioFile.parentFile, "$baseName.lrc")
                if (lrcFile.exists() && lrcFile.canRead()) {
                    return@withContext LocalLrcResult(
                        content = lrcFile.readText(Charsets.UTF_8),
                        pathOrUri = lrcFile.absolutePath
                    )
                }
            }

            queryMediaStoreLrc(context, "$baseName.lrc")
        }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file" || uri.scheme == null) {
            return uri.lastPathSegment?.substringAfterLast('/')
        }
        val queried = try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
        return queried?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    @Suppress("DEPRECATION")
    private fun resolveFilePathFromUri(context: Context, uri: Uri): String? {
        if (uri.scheme != "content") return null
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryMediaStoreLrc(context: Context, lrcFileName: String): LocalLrcResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DISPLAY_NAME),
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} = ?",
                arrayOf(lrcFileName),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID))
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val text = context.contentResolver.openInputStream(contentUri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                    if (!text.isNullOrBlank()) {
                        return LocalLrcResult(content = text, pathOrUri = contentUri.toString())
                    }
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
