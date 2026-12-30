package com.mykaraoke.app.data.db

import kotlinx.coroutines.flow.Flow

interface PlaylistDao {
    fun observePlaylistsWithSongs(): Flow<List<PlaylistWithSongs>>
    fun observePlaylistWithSongs(playlistId: Long): Flow<PlaylistWithSongs?>
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long
    suspend fun deletePlaylist(playlist: PlaylistEntity): Int
    suspend fun deletePlaylistById(playlistId: Long): Int
    suspend fun renamePlaylist(playlistId: Long, name: String): Int
    suspend fun addSongToPlaylist(crossRef: PlaylistSongCrossRef): Long
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long): Int
}
