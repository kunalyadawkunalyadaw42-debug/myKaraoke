package com.mykaraoke.app.data.db

data class SongEntity(
    val id: Long = 0L,
    val title: String,
    val artist: String = "Unknown Artist",
    val album: String = "",
    val durationMs: Long = 0L,
    val uriString: String = "",
    val isLocal: Boolean = true,
    val isFavorite: Boolean = false,
    val lastPlayedAt: Long = 0L,
    val dateAddedAt: Long = System.currentTimeMillis(),
    val lrcLyrics: String = "",
    val localLrcPath: String? = null,
    val lyricsOffsetMs: Long = 0L,
    val spotifyUrl: String? = null
)
