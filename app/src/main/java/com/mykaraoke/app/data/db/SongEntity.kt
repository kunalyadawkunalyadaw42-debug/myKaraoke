package com.mykaraoke.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "songs",
    indices = [
        Index(value = ["uriString"]),
        Index(value = ["title", "artist"])
    ]
)
data class SongEntity(
    @PrimaryKey(autoGenerate = true)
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
