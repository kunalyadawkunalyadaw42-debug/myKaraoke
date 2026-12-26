package com.mykaraoke.app.data.repository

import android.content.Context
import com.mykaraoke.app.data.db.SongEntity
import com.mykaraoke.app.data.importer.SpotifyLinkImporter
import com.mykaraoke.app.data.importer.YouTubeHelper
import com.mykaraoke.app.data.lyrics.LrclibClient
import com.mykaraoke.app.data.sources.AudiusSource
import com.mykaraoke.app.data.sources.JioSaavnSource
import com.mykaraoke.app.data.sources.MusicSourceType
import com.mykaraoke.app.data.sources.PipedYouTubeSource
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
    private val pipedYouTubeSource: PipedYouTubeSource = PipedYouTubeSource(),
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
                    val saavnDeferred = async { jioSaavnSource.getTrendingOrQuery("top hits", limit = 8) }
                    val audiusDeferred = async { audiusSource.getTrending(limit = 8) }
                    val ytDeferred = async {
                        pipedYouTubeSource.search("popular song karaoke", appendKaraoke = false, limit = 6)
                    }
                    interleave(
                        localTracks,
                        saavnDeferred.await(),
                        audiusDeferred.await(),
                        ytDeferred.await()
                    )
                }
                HomeFeedFilter.MOOD -> {
                    val saavnDeferred = async { jioSaavnSource.getTrendingOrQuery("acoustic chill romantic", limit = 8) }
                    val audiusDeferred = async { audiusSource.getTrending(genre = "Acoustic", limit = 8) }
                    val ytDeferred = async {
                        pipedYouTubeSource.search("acoustic chill karaoke", appendKaraoke = false, limit = 6)
                    }
                    interleave(
                        saavnDeferred.await(),
                        audiusDeferred.await(),
                        ytDeferred.await()
                    )
                }
                HomeFeedFilter.KARAOKE -> {
                    val ytDeferred = async {
                        pipedYouTubeSource.search("karaoke instrumental hits", appendKaraoke = false, limit = 10)
                    }
                    val saavnDeferred = async { jioSaavnSource.getTrendingOrQuery("karaoke instrumental", limit = 8) }
                    val audiusDeferred = async { audiusSource.search("instrumental", limit = 8) }
                    interleave(
                        ytDeferred.await(),
                        saavnDeferred.await(),
                        audiusDeferred.await(),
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

            val ytDeferred = async {
                withTimeoutOrNull(6_000L) {
                    pipedYouTubeSource.search(trimmed, appendKaraoke = false, limit = 8)
                }.orEmpty()
            }
            val saavnDeferred = async {
                withTimeoutOrNull(6_000L) {
                    jioSaavnSource.getTrendingOrQuery(trimmed, limit = 8)
                }.orEmpty()
            }
            val audiusDeferred = async {
                withTimeoutOrNull(6_000L) {
                    audiusSource.search(trimmed, limit = 8)
                }.orEmpty()
            }

            interleave(
                localMatches,
                saavnDeferred.await(),
                ytDeferred.await(),
                audiusDeferred.await()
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

        // 2. YouTube Link
        val ytId = YouTubeHelper.extractVideoId(trimmed)
        if (ytId != null) {
            val meta = pipedYouTubeSource.fetchTrackMetadata(ytId)
            val stream = pipedYouTubeSource.resolveAudioStreamUrl(ytId).orEmpty()
            val lyrics = lrclibClient.fetchLyrics(meta.title, meta.artist)?.lyrics.orEmpty()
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
                val lyrics = lrclibClient.fetchLyrics(track.title, track.artist)?.lyrics.orEmpty()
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

        // YouTube -> try Piped audio stream first so ExoPlayer + Vocal Remover works natively
        if (track.youtubeVideoId != null) {
            val resolvedStream = pipedYouTubeSource.resolveAudioStreamUrl(track.youtubeVideoId)
            if (!resolvedStream.isNullOrBlank()) {
                return@withContext track.copy(streamUrl = resolvedStream)
            }
            return@withContext track
        }

        // Spotify-imported track -> resolve audio stream from JioSaavn, Audius, or YouTube
        if (track.source == MusicSourceType.SPOTIFY) {
            val query = "${track.title} ${track.artist}".trim()
            val saavn = jioSaavnSource.getTrendingOrQuery(query, limit = 1).firstOrNull()
            if (saavn != null && saavn.streamUrl.isNotBlank()) {
                return@withContext track.copy(streamUrl = saavn.streamUrl, artworkUrl = saavn.artworkUrl)
            }
            val yt = pipedYouTubeSource.search(query, appendKaraoke = true, limit = 1).firstOrNull()
            if (yt?.youtubeVideoId != null) {
                val stream = pipedYouTubeSource.resolveAudioStreamUrl(yt.youtubeVideoId).orEmpty()
                return@withContext track.copy(
                    streamUrl = stream,
                    youtubeVideoId = yt.youtubeVideoId,
                    artworkUrl = yt.artworkUrl
                )
            }
            val audius = audiusSource.search(query, limit = 1).firstOrNull()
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
        return out.distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}_${it.source}" }
    }
}

fun SongEntity.toUnifiedTrack(): UnifiedTrack = UnifiedTrack(
    id = "db_$id",
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    streamUrl = uriString,
    source = when {
        isLocal && uriString.isNotBlank() -> MusicSourceType.LOCAL
        !spotifyUrl.isNullOrBlank() -> MusicSourceType.SPOTIFY
        else -> MusicSourceType.LOCAL
    },
    sourceUrl = spotifyUrl.orEmpty(),
    localSongId = id,
    isFavorite = isFavorite,
    cachedLyrics = lrcLyrics
)
