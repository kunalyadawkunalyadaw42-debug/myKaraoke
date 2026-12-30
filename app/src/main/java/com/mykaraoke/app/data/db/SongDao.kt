package com.mykaraoke.app.data.db

import kotlinx.coroutines.flow.Flow

interface SongDao {
    fun observeAllSongs(): Flow<List<SongEntity>>
    fun observeFavoriteSongs(): Flow<List<SongEntity>>
    fun observeRecentSongs(): Flow<List<SongEntity>>
    suspend fun getSongById(songId: Long): SongEntity?
    fun observeSongById(songId: Long): Flow<SongEntity?>
    suspend fun findByUri(uriString: String): SongEntity?
    suspend fun findByTitleAndArtist(title: String, artist: String): SongEntity?
    suspend fun insert(song: SongEntity): Long
    suspend fun insertAll(songs: List<SongEntity>): List<Long>
    suspend fun update(song: SongEntity): Int
    suspend fun delete(song: SongEntity): Int
    suspend fun deleteById(songId: Long): Int
    suspend fun setFavorite(songId: Long, isFavorite: Boolean): Int
    suspend fun markPlayed(songId: Long, timestamp: Long = System.currentTimeMillis()): Int
    suspend fun updateLyrics(songId: Long, lyrics: String, localLrcPath: String? = null): Int
    suspend fun updateLyricsOffset(songId: Long, offsetMs: Long): Int
    suspend fun attachLocalAudio(songId: Long, uriString: String, durationMs: Long): Int
}
