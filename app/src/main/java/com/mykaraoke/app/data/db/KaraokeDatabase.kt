package com.mykaraoke.app.data.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Lightweight SQLiteOpenHelper database matching the exact original myKaraoke schema.
 * Eliminates Room 2.6.1 + KSP2 codegen incompatibilities with Kotlin 2.5.0.
 */
class KaraokeDatabase private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    "my_karaoke.db",
    null,
    1
) {

    private val lock = Any()
    private val songsFlow = MutableStateFlow<List<SongEntity>>(emptyList())
    private val playlistsFlow = MutableStateFlow<List<PlaylistWithSongs>>(emptyList())

    private val songDaoImpl: SongDao = SqliteSongDao()
    private val playlistDaoImpl: PlaylistDao = SqlitePlaylistDao()

    init {
        refreshAll()
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS songs (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                album TEXT NOT NULL,
                durationMs INTEGER NOT NULL,
                uriString TEXT NOT NULL,
                isLocal INTEGER NOT NULL,
                isFavorite INTEGER NOT NULL,
                lastPlayedAt INTEGER NOT NULL,
                dateAddedAt INTEGER NOT NULL,
                lrcLyrics TEXT NOT NULL,
                localLrcPath TEXT,
                lyricsOffsetMs INTEGER NOT NULL,
                spotifyUrl TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_songs_uri ON songs(uriString)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_songs_title_artist ON songs(title, artist)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playlists (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                sourceUrl TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playlist_songs (
                playlistId INTEGER NOT NULL,
                songId INTEGER NOT NULL,
                addedAt INTEGER NOT NULL,
                PRIMARY KEY(playlistId, songId),
                FOREIGN KEY(playlistId) REFERENCES playlists(id) ON DELETE CASCADE,
                FOREIGN KEY(songId) REFERENCES songs(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun songDao(): SongDao = songDaoImpl
    fun playlistDao(): PlaylistDao = playlistDaoImpl

    private fun refreshAll() {
        synchronized(lock) {
            val db = readableDatabase
            val allSongs = querySongs(db, "SELECT * FROM songs ORDER BY dateAddedAt DESC", null)
            songsFlow.value = allSongs

            val songMap = allSongs.associateBy { it.id }
            val playlists = mutableListOf<PlaylistEntity>()
            db.rawQuery("SELECT * FROM playlists ORDER BY createdAt DESC", null).use { c ->
                while (c.moveToNext()) {
                    playlists.add(
                        PlaylistEntity(
                            id = c.getLong(c.getColumnIndexOrThrow("id")),
                            name = c.getString(c.getColumnIndexOrThrow("name")),
                            createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt")),
                            sourceUrl = c.getStringOrNull("sourceUrl")
                        )
                    )
                }
            }
            val links = mutableMapOf<Long, MutableList<Long>>()
            db.rawQuery("SELECT playlistId, songId FROM playlist_songs ORDER BY addedAt ASC", null).use { c ->
                while (c.moveToNext()) {
                    val plId = c.getLong(0)
                    val sId = c.getLong(1)
                    links.getOrPut(plId) { mutableListOf() }.add(sId)
                }
            }
            playlistsFlow.value = playlists.map { pl ->
                PlaylistWithSongs(
                    playlist = pl,
                    songs = links[pl.id].orEmpty().mapNotNull { songMap[it] }
                )
            }
        }
    }

    private fun querySongs(db: SQLiteDatabase, sql: String, args: Array<String>?): List<SongEntity> {
        val out = mutableListOf<SongEntity>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                out.add(c.toSongEntity())
            }
        }
        return out
    }

    private fun Cursor.getStringOrNull(col: String): String? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getString(idx)
    }

    private fun Cursor.toSongEntity(): SongEntity = SongEntity(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        artist = getString(getColumnIndexOrThrow("artist")),
        album = getString(getColumnIndexOrThrow("album")),
        durationMs = getLong(getColumnIndexOrThrow("durationMs")),
        uriString = getString(getColumnIndexOrThrow("uriString")),
        isLocal = getInt(getColumnIndexOrThrow("isLocal")) != 0,
        isFavorite = getInt(getColumnIndexOrThrow("isFavorite")) != 0,
        lastPlayedAt = getLong(getColumnIndexOrThrow("lastPlayedAt")),
        dateAddedAt = getLong(getColumnIndexOrThrow("dateAddedAt")),
        lrcLyrics = getString(getColumnIndexOrThrow("lrcLyrics")),
        localLrcPath = getStringOrNull("localLrcPath"),
        lyricsOffsetMs = getLong(getColumnIndexOrThrow("lyricsOffsetMs")),
        spotifyUrl = getStringOrNull("spotifyUrl")
    )

    private fun SongEntity.toContentValues(includeId: Boolean = false): ContentValues = ContentValues().apply {
        if (includeId && id > 0L) put("id", id)
        put("title", title)
        put("artist", artist)
        put("album", album)
        put("durationMs", durationMs)
        put("uriString", uriString)
        put("isLocal", if (isLocal) 1 else 0)
        put("isFavorite", if (isFavorite) 1 else 0)
        put("lastPlayedAt", lastPlayedAt)
        put("dateAddedAt", dateAddedAt)
        put("lrcLyrics", lrcLyrics)
        put("localLrcPath", localLrcPath)
        put("lyricsOffsetMs", lyricsOffsetMs)
        put("spotifyUrl", spotifyUrl)
    }

    private inner class SqliteSongDao : SongDao {
        override fun observeAllSongs(): Flow<List<SongEntity>> = songsFlow

        override fun observeFavoriteSongs(): Flow<List<SongEntity>> =
            songsFlow.map { list -> list.filter { it.isFavorite }.sortedBy { it.title.lowercase() } }

        override fun observeRecentSongs(): Flow<List<SongEntity>> =
            songsFlow.map { list -> list.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }.take(50) }

        override suspend fun getSongById(songId: Long): SongEntity? = withContext(Dispatchers.IO) {
            synchronized(lock) {
                querySongs(readableDatabase, "SELECT * FROM songs WHERE id = ? LIMIT 1", arrayOf(songId.toString())).firstOrNull()
            }
        }

        override fun observeSongById(songId: Long): Flow<SongEntity?> =
            songsFlow.map { list -> list.firstOrNull { it.id == songId } }

        override suspend fun findByUri(uriString: String): SongEntity? = withContext(Dispatchers.IO) {
            if (uriString.isBlank()) return@withContext null
            synchronized(lock) {
                querySongs(
                    readableDatabase,
                    "SELECT * FROM songs WHERE uriString = ? AND uriString != '' LIMIT 1",
                    arrayOf(uriString)
                ).firstOrNull()
            }
        }

        override suspend fun findByTitleAndArtist(title: String, artist: String): SongEntity? = withContext(Dispatchers.IO) {
            synchronized(lock) {
                querySongs(
                    readableDatabase,
                    "SELECT * FROM songs WHERE LOWER(title) = LOWER(?) AND LOWER(artist) = LOWER(?) LIMIT 1",
                    arrayOf(title, artist)
                ).firstOrNull()
            }
        }

        override suspend fun insert(song: SongEntity): Long = withContext(Dispatchers.IO) {
            val id = synchronized(lock) {
                writableDatabase.insertWithOnConflict("songs", null, song.toContentValues(includeId = true), SQLiteDatabase.CONFLICT_REPLACE)
            }
            refreshAll()
            id
        }

        override suspend fun insertAll(songs: List<SongEntity>): List<Long> = withContext(Dispatchers.IO) {
            val ids = synchronized(lock) {
                val db = writableDatabase
                db.beginTransaction()
                try {
                    val res = songs.map { s ->
                        db.insertWithOnConflict("songs", null, s.toContentValues(includeId = true), SQLiteDatabase.CONFLICT_REPLACE)
                    }
                    db.setTransactionSuccessful()
                    res
                } finally {
                    db.endTransaction()
                }
            }
            refreshAll()
            ids
        }

        override suspend fun update(song: SongEntity): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.update("songs", song.toContentValues(), "id = ?", arrayOf(song.id.toString()))
            }
            refreshAll()
            n
        }

        override suspend fun delete(song: SongEntity): Int = deleteById(song.id)

        override suspend fun deleteById(songId: Long): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.delete("songs", "id = ?", arrayOf(songId.toString()))
            }
            refreshAll()
            n
        }

        override suspend fun setFavorite(songId: Long, isFavorite: Boolean): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.update(
                    "songs",
                    ContentValues().apply { put("isFavorite", if (isFavorite) 1 else 0) },
                    "id = ?",
                    arrayOf(songId.toString())
                )
            }
            refreshAll()
            n
        }

        override suspend fun markPlayed(songId: Long, timestamp: Long): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.update(
                    "songs",
                    ContentValues().apply { put("lastPlayedAt", timestamp) },
                    "id = ?",
                    arrayOf(songId.toString())
                )
            }
            refreshAll()
            n
        }

        override suspend fun updateLyrics(songId: Long, lyrics: String, localLrcPath: String?): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.update(
                    "songs",
                    ContentValues().apply {
                        put("lrcLyrics", lyrics)
                        put("localLrcPath", localLrcPath)
                    },
                    "id = ?",
                    arrayOf(songId.toString())
                )
            }
            refreshAll()
            n
        }

        override suspend fun updateLyricsOffset(songId: Long, offsetMs: Long): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.update(
                    "songs",
                    ContentValues().apply { put("lyricsOffsetMs", offsetMs) },
                    "id = ?",
                    arrayOf(songId.toString())
                )
            }
            refreshAll()
            n
        }

        override suspend fun attachLocalAudio(songId: Long, uriString: String, durationMs: Long): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.update(
                    "songs",
                    ContentValues().apply {
                        put("uriString", uriString)
                        put("isLocal", 1)
                        put("durationMs", durationMs)
                    },
                    "id = ?",
                    arrayOf(songId.toString())
                )
            }
            refreshAll()
            n
        }
    }

    private inner class SqlitePlaylistDao : PlaylistDao {
        override fun observePlaylistsWithSongs(): Flow<List<PlaylistWithSongs>> = playlistsFlow

        override fun observePlaylistWithSongs(playlistId: Long): Flow<PlaylistWithSongs?> =
            playlistsFlow.map { list -> list.firstOrNull { it.playlist.id == playlistId } }

        override suspend fun insertPlaylist(playlist: PlaylistEntity): Long = withContext(Dispatchers.IO) {
            val id = synchronized(lock) {
                val cv = ContentValues().apply {
                    if (playlist.id > 0L) put("id", playlist.id)
                    put("name", playlist.name)
                    put("createdAt", playlist.createdAt)
                    put("sourceUrl", playlist.sourceUrl)
                }
                writableDatabase.insertWithOnConflict("playlists", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            refreshAll()
            id
        }

        override suspend fun deletePlaylist(playlist: PlaylistEntity): Int = deletePlaylistById(playlist.id)

        override suspend fun deletePlaylistById(playlistId: Long): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.delete("playlists", "id = ?", arrayOf(playlistId.toString()))
            }
            refreshAll()
            n
        }

        override suspend fun renamePlaylist(playlistId: Long, name: String): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.update(
                    "playlists",
                    ContentValues().apply { put("name", name) },
                    "id = ?",
                    arrayOf(playlistId.toString())
                )
            }
            refreshAll()
            n
        }

        override suspend fun addSongToPlaylist(crossRef: PlaylistSongCrossRef): Long = withContext(Dispatchers.IO) {
            val id = synchronized(lock) {
                val cv = ContentValues().apply {
                    put("playlistId", crossRef.playlistId)
                    put("songId", crossRef.songId)
                    put("addedAt", crossRef.addedAt)
                }
                writableDatabase.insertWithOnConflict("playlist_songs", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
            }
            refreshAll()
            id
        }

        override suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long): Int = withContext(Dispatchers.IO) {
            val n = synchronized(lock) {
                writableDatabase.delete(
                    "playlist_songs",
                    "playlistId = ? AND songId = ?",
                    arrayOf(playlistId.toString(), songId.toString())
                )
            }
            refreshAll()
            n
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: KaraokeDatabase? = null

        fun getInstance(context: Context): KaraokeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: KaraokeDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
