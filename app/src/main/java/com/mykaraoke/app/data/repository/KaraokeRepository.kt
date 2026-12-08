package com.mykaraoke.app.data.repository

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.mykaraoke.app.data.db.KaraokeDatabase
import com.mykaraoke.app.data.db.PlaylistEntity
import com.mykaraoke.app.data.db.PlaylistSongCrossRef
import com.mykaraoke.app.data.db.PlaylistWithSongs
import com.mykaraoke.app.data.db.SongEntity
import com.mykaraoke.app.data.importer.SpotifyLinkImporter
import com.mykaraoke.app.data.lyrics.LocalLrcLoader
import com.mykaraoke.app.data.lyrics.LrclibClient
import com.mykaraoke.app.data.lyrics.LyricsFetchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class SpotifyImportSummary(
    val playlistName: String?,
    val importedCount: Int,
    val lyricsFetchedCount: Int,
    val firstSongId: Long?
)

class KaraokeRepository(
    private val context: Context,
    private val database: KaraokeDatabase = KaraokeDatabase.getInstance(context),
    private val lrclibClient: LrclibClient = LrclibClient(),
    private val spotifyImporter: SpotifyLinkImporter = SpotifyLinkImporter()
) {

    private val songDao = database.songDao()
    private val playlistDao = database.playlistDao()

    fun observeAllSongs(): Flow<List<SongEntity>> = songDao.observeAllSongs()
    fun observeFavoriteSongs(): Flow<List<SongEntity>> = songDao.observeFavoriteSongs()
    fun observeRecentSongs(): Flow<List<SongEntity>> = songDao.observeRecentSongs()
    fun observePlaylistsWithSongs(): Flow<List<PlaylistWithSongs>> = playlistDao.observePlaylistsWithSongs()
    fun observeSongById(songId: Long): Flow<SongEntity?> = songDao.observeSongById(songId)

    suspend fun getSongById(songId: Long): SongEntity? = songDao.getSongById(songId)

    suspend fun insertOrUpdateTrack(song: SongEntity): Long = withContext(Dispatchers.IO) {
        val existingByUri = if (song.uriString.isNotBlank()) songDao.findByUri(song.uriString) else null
        val existing = existingByUri ?: songDao.findByTitleAndArtist(song.title, song.artist)
        if (existing != null) {
            val merged = existing.copy(
                uriString = song.uriString.ifBlank { existing.uriString },
                durationMs = if (song.durationMs > 0L) song.durationMs else existing.durationMs,
                lrcLyrics = existing.lrcLyrics.ifBlank { song.lrcLyrics },
                spotifyUrl = song.spotifyUrl ?: existing.spotifyUrl
            )
            songDao.update(merged)
            return@withContext existing.id
        }
        songDao.insert(song)
    }

    suspend fun importLocalAudioUris(uris: List<Uri>): List<Long> = withContext(Dispatchers.IO) {
        val insertedIds = mutableListOf<Long>()
        for (uri in uris) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Non-persistable URI (e.g. from certain file managers); still readable in-session
            } catch (_: Exception) {
            }

            val uriStr = uri.toString()
            val existing = songDao.findByUri(uriStr)
            if (existing != null) {
                insertedIds.add(existing.id)
                continue
            }

            val metadata = extractAudioMetadata(uri)
            val localLrc = LocalLrcLoader.findMatchingLrc(context, uriStr)

            val entity = SongEntity(
                title = metadata.title,
                artist = metadata.artist,
                album = metadata.album,
                durationMs = metadata.durationMs,
                uriString = uriStr,
                isLocal = true,
                lrcLyrics = localLrc?.content.orEmpty(),
                localLrcPath = localLrc?.pathOrUri
            )
            val id = songDao.insert(entity)
            insertedIds.add(id)
        }
        insertedIds
    }

    suspend fun scanDeviceAudioFiles(): Int = withContext(Dispatchers.IO) {
        var addedCount = 0
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val displayCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val displayName = cursor.getString(displayCol).orEmpty()
                    // Skip MyKaraoke recordings from Music Library scan
                    if (displayName.endsWith(".m4a", ignoreCase = true) &&
                        displayName.startsWith("Karaoke_", ignoreCase = true)
                    ) {
                        continue
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId
                    ).toString()

                    if (songDao.findByUri(contentUri) != null) continue

                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val title = rawTitle.ifBlank {
                        displayName.substringBeforeLast('.').ifBlank { "Untitled Track" }
                    }
                    val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val album = cursor.getString(albumCol).orEmpty().trim()
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)

                    val localLrc = LocalLrcLoader.findMatchingLrc(context, contentUri)
                    songDao.insert(
                        SongEntity(
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            uriString = contentUri,
                            isLocal = true,
                            lrcLyrics = localLrc?.content.orEmpty(),
                            localLrcPath = localLrc?.pathOrUri
                        )
                    )
                    addedCount++
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted
        } catch (_: Exception) {
        }
        addedCount
    }

    suspend fun toggleFavorite(song: SongEntity) {
        songDao.setFavorite(song.id, !song.isFavorite)
    }

    suspend fun deleteSong(song: SongEntity) {
        songDao.delete(song)
    }

    suspend fun markSongPlayed(songId: Long) {
        songDao.markPlayed(songId, System.currentTimeMillis())
    }

    suspend fun createPlaylist(name: String): Long {
        return playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        playlistDao.renamePlaylist(playlistId, name.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylistById(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        playlistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = songId))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun attachLocalAudioToSong(songId: Long, uri: Uri) = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }
        val meta = extractAudioMetadata(uri)
        songDao.attachLocalAudio(songId, uri.toString(), meta.durationMs)
    }

    suspend fun loadCachedOrLocalLyrics(song: SongEntity): String = withContext(Dispatchers.IO) {
        if (song.lrcLyrics.isNotBlank()) return@withContext song.lrcLyrics
        if (song.isLocal && song.uriString.isNotBlank()) {
            val local = LocalLrcLoader.findMatchingLrc(context, song.uriString)
            if (local != null && local.content.isNotBlank()) {
                songDao.updateLyrics(song.id, local.content, local.pathOrUri)
                return@withContext local.content
            }
        }
        ""
    }

    suspend fun fetchAndCacheLyrics(song: SongEntity): LyricsFetchResult? = withContext(Dispatchers.IO) {
        val result = lrclibClient.fetchLyrics(song.title, song.artist)
        if (result != null && result.lyrics.isNotBlank()) {
            songDao.updateLyrics(song.id, result.lyrics, song.localLrcPath)
        }
        result
    }

    suspend fun fetchLyricsDirect(title: String, artist: String = ""): LyricsFetchResult? {
        return lrclibClient.fetchLyrics(title, artist)
    }

    suspend fun saveManualLyrics(songId: Long, lyrics: String) {
        songDao.updateLyrics(songId, lyrics.trim(), null)
    }

    suspend fun updateLyricsOffset(songId: Long, offsetMs: Long) {
        songDao.updateLyricsOffset(songId, offsetMs)
    }

    suspend fun importSpotifyLink(url: String): Result<SpotifyImportSummary> = withContext(Dispatchers.IO) {
        val importResult = spotifyImporter.importFromLink(url)
        importResult.map { parsed ->
            val playlistId = if (parsed.isPlaylist && !parsed.playlistName.isNullOrBlank()) {
                playlistDao.insertPlaylist(
                    PlaylistEntity(
                        name = parsed.playlistName,
                        sourceUrl = parsed.sourceUrl
                    )
                )
            } else null

            val songIds = mutableListOf<Long>()
            for (track in parsed.tracks) {
                val existing = songDao.findByTitleAndArtist(track.title, track.artist)
                val songId = if (existing != null) {
                    existing.id
                } else {
                    songDao.insert(
                        SongEntity(
                            title = track.title,
                            artist = track.artist,
                            durationMs = track.durationMs,
                            uriString = "",
                            isLocal = false,
                            spotifyUrl = track.spotifyUrl
                        )
                    )
                }
                songIds.add(songId)
                if (playlistId != null) {
                    playlistDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId, songId))
                }
            }

            // Automatically fetch synced lyrics from LRCLIB (bounded concurrency to stay light)
            val semaphore = Semaphore(3)
            var lyricsFetched = 0
            coroutineScope {
                val jobs = songIds.take(25).map { id ->
                    async {
                        semaphore.withPermit {
                            val song = songDao.getSongById(id) ?: return@withPermit false
                            if (song.lrcLyrics.isNotBlank()) return@withPermit true
                            val res = lrclibClient.fetchLyrics(song.title, song.artist)
                            if (res != null && res.lyrics.isNotBlank()) {
                                songDao.updateLyrics(song.id, res.lyrics, null)
                                true
                            } else {
                                false
                            }
                        }
                    }
                }
                lyricsFetched = jobs.awaitAll().count { it }
            }

            SpotifyImportSummary(
                playlistName = parsed.playlistName,
                importedCount = songIds.size,
                lyricsFetchedCount = lyricsFetched,
                firstSongId = songIds.firstOrNull()
            )
        }
    }

    private data class AudioMetadata(
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long
    )

    private fun extractAudioMetadata(uri: Uri): AudioMetadata {
        val displayName = resolveDisplayName(uri)
        val fallbackTitle = displayName?.substringBeforeLast('.')?.ifBlank { null } ?: "Untitled Audio"

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.ifBlank { null } ?: fallbackTitle
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.ifBlank { null } ?: "Unknown Artist"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim().orEmpty()
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            AudioMetadata(title, artist, album, durationMs)
        } catch (_: Exception) {
            AudioMetadata(fallbackTitle, "Unknown Artist", "", 0L)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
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
}
