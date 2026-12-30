package com.mykaraoke.app.data.repository

import android.content.Context
import com.mykaraoke.app.data.db.SongEntity
import com.mykaraoke.app.data.importer.SpotifyLinkImporter
import com.mykaraoke.app.data.importer.YouTubeHelper
import com.mykaraoke.app.data.lyrics.LrclibClient
import com.mykaraoke.app.data.sources.AudiusSource
import com.mykaraoke.app.data.sources.JioSaavnSource
import com.mykaraoke.app.data.sources.MusicSourceType
import com.mykaraoke.app.data.sources.SimpMusicCatalogSource
import com.mykaraoke.app.data.sources.UnifiedTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class HomeFeedFilter(val label: String) {
    ALL("All"),
    MOOD("Mood"),
    KARAOKE("Karaoke")
}

data class LinkImportOutcome(
    val title: String,
    val tracks: List<UnifiedTrack>,
    val lyricsCount: Int
)

class MusicCatalogRepository(
    private val context: Context,
    private val karaokeRepository: KaraokeRepository,
    private val jioSaavnSource: JioSaavnSource = JioSaavnSource(),
    private val audiusSource: AudiusSource = AudiusSource(),
    private val spotifyImporter: SpotifyLinkImporter = SpotifyLinkImporter(),
    private val lrclibClient: LrclibClient = LrclibClient()
) {

    suspend fun fetchHomeFeed(
        filter: HomeFeedFilter,
        localSongs: List<SongEntity>
    ): List<UnifiedTrack> = withContext(Dispatchers.IO) {
        coroutineScope {
            val localTracks = localSongs
                .filter { it.uriString.isNotBlank() }
                .take(8)
                .map { it.toUnifiedTrack() }

            when (filter) {
                HomeFeedFilter.ALL -> {
                    val simpDef = async { SimpMusicCatalogSource.fetchHomeTracks(limit = 16) }
                    val saavnDef = async { runCatching { jioSaavnSource.getTrendingOrQuery("top hits", limit = 6) }.getOrDefault(emptyList()) }
                    interleave(
                        localTracks,
                        simpDef.await(),
                        saavnDef.await()
                    )
                }
                HomeFeedFilter.MOOD -> {
                    val simpDef = async { SimpMusicCatalogSource.fetchHomeTracks(moodQuery = "acoustic chill romantic hits", limit = 16) }
                    val audiusDef = async { runCatching { audiusSource.getTrending(genre = "Acoustic", limit = 6) }.getOrDefault(emptyList()) }
                    interleave(
                        simpDef.await(),
                        audiusDef.await()
                    )
                }
                HomeFeedFilter.KARAOKE -> {
                    val simpDef = async { SimpMusicCatalogSource.fetchHomeTracks(moodQuery = "karaoke instrumental hits", limit = 16) }
                    val saavnDef = async { runCatching { jioSaavnSource.getTrendingOrQuery("karaoke instrumental", limit = 6) }.getOrDefault(emptyList()) }
                    interleave(
                        simpDef.await(),
                        saavnDef.await(),
                        localTracks
                    )
                }
            }
        }
    }

    suspend fun searchAllSources(
        query: String,
        localSongs: List<SongEntity>
    ): List<UnifiedTrack> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        coroutineScope {
            val localMatches = localSongs
                .filter {
                    it.title.contains(trimmed, ignoreCase = true) ||
                        it.artist.contains(trimmed, ignoreCase = true)
                }
                .map { it.toUnifiedTrack() }

            val simpDef = async {
                withTimeoutOrNull(10_000L) {
                    SimpMusicCatalogSource.searchSongs(trimmed, limit = 16)
                }.orEmpty()
            }
            val saavnDef = async {
                withTimeoutOrNull(6_000L) {
                    runCatching { jioSaavnSource.getTrendingOrQuery(trimmed, limit = 6) }.getOrDefault(emptyList())
                }.orEmpty()
            }

            interleave(
                localMatches,
                simpDef.await(),
                saavnDef.await()
            )
        }
    }

    suspend fun importAnyLink(rawUrl: String): Result<LinkImportOutcome> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please paste a Spotify, YouTube, or JioSaavn link."))
        }

        // 1. Spotify Track / Playlist
        if (trimmed.contains("spotify.com", true) ||
            trimmed.contains("spotify.link", true) ||
            trimmed.contains("spotify:track:", true) ||
            trimmed.contains("spotify:playlist:", true)
        ) {
            val summaryRes = karaokeRepository.importSpotifyLink(trimmed)
            return@withContext summaryRes.map { summary ->
                val parsed = spotifyImporter.importFromLink(trimmed).getOrNull()
                val tracks = parsed?.tracks?.mapIndexed { idx, t ->
                    UnifiedTrack(
                        id = "spotify_${idx}_${t.title.hashCode()}",
                        title = t.title,
                        artist = t.artist,
                        durationMs = t.durationMs,
                        streamUrl = "",
                        source = MusicSourceType.SPOTIFY,
                        sourceUrl = t.spotifyUrl
                    )
                }.orEmpty()
                LinkImportOutcome(
                    title = summary.playlistName ?: tracks.firstOrNull()?.title ?: "Spotify Import",
                    tracks = tracks,
                    lyricsCount = summary.lyricsFetchedCount
                )
            }
        }

        // 2. YouTube Link (powered by SimpMusic)
        val ytId = YouTubeHelper.extractVideoId(trimmed)
        if (ytId != null) {
            val meta = SimpMusicCatalogSource.fetchTrackMetadata(ytId)
            val stream = SimpMusicCatalogSource.resolveAudioStreamUrl(ytId).orEmpty()
            val lyrics = SimpMusicCatalogSource.fetchLyrics(meta.title, meta.artist, ytId)?.lyrics
                ?: lrclibClient.fetchLyrics(meta.title, meta.artist)?.lyrics.orEmpty()
            val track = meta.copy(streamUrl = stream, cachedLyrics = lyrics)
            return@withContext Result.success(
                LinkImportOutcome(
                    title = track.title,
                    tracks = listOf(track),
                    lyricsCount = if (lyrics.isNotBlank()) 1 else 0
                )
            )
        }

        // 3. JioSaavn Link
        if (trimmed.contains("jiosaavn.com", true) || trimmed.contains("saavn.com", true)) {
            val songs = jioSaavnSource.importFromUrl(trimmed)
            if (songs.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Could not load tracks from JioSaavn link."))
            }
            var lyricsCount = 0
            val enriched = songs.take(10).map { track ->
                val lyrics = SimpMusicCatalogSource.fetchLyrics(track.title, track.artist)?.lyrics
                    ?: lrclibClient.fetchLyrics(track.title, track.artist)?.lyrics.orEmpty()
                if (lyrics.isNotBlank()) lyricsCount++
                track.copy(cachedLyrics = lyrics)
            }
            return@withContext Result.success(
                LinkImportOutcome(
                    title = enriched.first().title,
                    tracks = enriched,
                    lyricsCount = lyricsCount
                )
            )
        }

        Result.failure(IllegalArgumentException("Unsupported link. Paste a Spotify, YouTube, or JioSaavn URL."))
    }

    suspend fun resolvePlayableTrack(track: UnifiedTrack): UnifiedTrack = withContext(Dispatchers.IO) {
        if (track.streamUrl.isNotBlank()) return@withContext track

        // YouTube / SimpMusic -> extract playable stream via SimpMusic PipePipe + FaradayJS + BravePipe
        if (track.youtubeVideoId != null) {
            val resolvedStream = SimpMusicCatalogSource.resolveAudioStreamUrl(track.youtubeVideoId)
            if (!resolvedStream.isNullOrBlank()) {
                return@withContext track.copy(streamUrl = resolvedStream)
            }
            return@withContext track
        }

        // Spotify-imported track -> resolve audio stream via SimpMusic YouTube Music first, then JioSaavn/Audius
        if (track.source == MusicSourceType.SPOTIFY) {
            val query = "${track.title} ${track.artist}".trim()
            val yt = SimpMusicCatalogSource.searchSongs(query, limit = 1).firstOrNull()
            if (yt?.youtubeVideoId != null) {
                val stream = SimpMusicCatalogSource.resolveAudioStreamUrl(yt.youtubeVideoId).orEmpty()
                if (stream.isNotBlank()) {
                    return@withContext track.copy(
                        streamUrl = stream,
                        youtubeVideoId = yt.youtubeVideoId,
                        artworkUrl = yt.artworkUrl.ifBlank { track.artworkUrl }
                    )
                }
            }
            val saavn = runCatching { jioSaavnSource.getTrendingOrQuery(query, limit = 1).firstOrNull() }.getOrNull()
            if (saavn != null && saavn.streamUrl.isNotBlank()) {
                return@withContext track.copy(streamUrl = saavn.streamUrl, artworkUrl = saavn.artworkUrl)
            }
            val audius = runCatching { audiusSource.search(query, limit = 1).firstOrNull() }.getOrNull()
            if (audius != null && audius.streamUrl.isNotBlank()) {
                return@withContext track.copy(streamUrl = audius.streamUrl, artworkUrl = audius.artworkUrl)
            }
        }

        track
    }

    private fun interleave(vararg lists: List<UnifiedTrack>): List<UnifiedTrack> {
        val out = mutableListOf<UnifiedTrack>()
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (list in lists) {
                if (i < list.size) out.add(list[i])
            }
        }
        return out.distinctBy { "${it.source.name}:${it.id}" }
    }
}

fun SongEntity.toUnifiedTrack(): UnifiedTrack = UnifiedTrack(
    id = "local_$id",
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    streamUrl = uriString,
    source = if (isLocal) MusicSourceType.LOCAL else MusicSourceType.SPOTIFY,
    sourceUrl = spotifyUrl.orEmpty(),
    localSongId = id,
    isFavorite = isFavorite,
    cachedLyrics = lrcLyrics
)
