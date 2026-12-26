package com.mykaraoke.app.data.sources

import com.mykaraoke.app.data.db.SongEntity

enum class MusicSourceType(val badge: String) {
    LOCAL("Local"),
    JIOSAAVN("JioSaavn"),
    AUDIUS("Audius"),
    YOUTUBE("YouTube"),
    SPOTIFY("Spotify")
}

data class UnifiedTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val streamUrl: String = "",
    val source: MusicSourceType,
    val sourceUrl: String = "",
    val youtubeVideoId: String? = null,
    val artworkUrl: String = "",
    val localSongId: Long? = null,
    val isFavorite: Boolean = false,
    val cachedLyrics: String = ""
) {
    fun toSongEntity(): SongEntity = SongEntity(
        id = localSongId ?: 0L,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        uriString = streamUrl,
        isLocal = source == MusicSourceType.LOCAL,
        isFavorite = isFavorite,
        lrcLyrics = cachedLyrics,
        spotifyUrl = sourceUrl.takeIf { it.isNotBlank() }
    )
}
