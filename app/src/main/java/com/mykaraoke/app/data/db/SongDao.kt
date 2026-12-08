package com.mykaraoke.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {

    @Query("SELECT * FROM songs ORDER BY dateAddedAt DESC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavoriteSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 50")
    fun observeRecentSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    suspend fun getSongById(songId: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    fun observeSongById(songId: Long): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE uriString = :uriString AND uriString != '' LIMIT 1")
    suspend fun findByUri(uriString: String): SongEntity?

    @Query("SELECT * FROM songs WHERE LOWER(title) = LOWER(:title) AND LOWER(artist) = LOWER(:artist) LIMIT 1")
    suspend fun findByTitleAndArtist(title: String, artist: String): SongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(song: SongEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(songs: List<SongEntity>): List<Long>

    @Update
    suspend fun update(song: SongEntity)

    @Delete
    suspend fun delete(song: SongEntity)

    @Query("DELETE FROM songs WHERE id = :songId")
    suspend fun deleteById(songId: Long)

    @Query("UPDATE songs SET isFavorite = :isFavorite WHERE id = :songId")
    suspend fun setFavorite(songId: Long, isFavorite: Boolean)

    @Query("UPDATE songs SET lastPlayedAt = :timestamp WHERE id = :songId")
    suspend fun markPlayed(songId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE songs SET lrcLyrics = :lyrics, localLrcPath = :localLrcPath WHERE id = :songId")
    suspend fun updateLyrics(songId: Long, lyrics: String, localLrcPath: String? = null)

    @Query("UPDATE songs SET lyricsOffsetMs = :offsetMs WHERE id = :songId")
    suspend fun updateLyricsOffset(songId: Long, offsetMs: Long)

    @Query("UPDATE songs SET uriString = :uriString, isLocal = 1, durationMs = :durationMs WHERE id = :songId")
    suspend fun attachLocalAudio(songId: Long, uriString: String, durationMs: Long)
}
