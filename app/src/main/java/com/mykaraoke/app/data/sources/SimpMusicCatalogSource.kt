/*
 * myKaraoke — SimpMusic library integration
 * Based on SimpMusic by maxrave-dev (https://github.com/maxrave-dev/SimpMusic)
 * Licensed under GNU General Public License v3.0 (see simpmusic/LICENSE_SIMPMUSIC).
 */

package com.mykaraoke.app.data.sources

import android.util.Log
import com.maxrave.kotlinytmusicscraper.YouTube
import com.maxrave.kotlinytmusicscraper.YouTube.SearchFilter
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.VideoItem
import com.maxrave.kotlinytmusicscraper.models.YouTubeLocale
import com.mykaraoke.app.data.lyrics.LyricsFetchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.simpmusic.lyrics.LyricsSearch
import org.simpmusic.lyrics.SimpMusicLyricsClient
import org.simpmusic.lyrics.domain.Lyrics
import java.util.concurrent.ConcurrentHashMap

object SimpMusicCatalogSource {

    private const val TAG = "SimpMusicCatalog"
    private const val STREAM_CACHE_TTL_MS = 35 * 60 * 1000L

    private val youTube: YouTube by lazy {
        YouTube().apply {
            locale = YouTubeLocale(gl = "IN", hl = "en")
        }
    }

    private val lyricsClient: SimpMusicLyricsClient by lazy { SimpMusicLyricsClient() }

    private val streamCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val lyricsCache = ConcurrentHashMap<String, LyricsFetchResult>()

    fun setCookie(cookie: String?) {
        runCatching {
            youTube.cookie = cookie?.takeIf { it.isNotBlank() }
            streamCache.clear()
        }
    }

    fun hasCookie(): Boolean = !youTube.cookie.isNullOrBlank()

    fun mediaHeadersForUrl(url: String): Map<String, String> {
        val lower = url.lowercase()
        return if (lower.contains("googlevideo.com") || lower.contains("youtube.com")) {
            mapOf(
                "User-Agent" to "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15",
                "Origin" to "https://music.youtube.com",
                "Referer" to "https://music.youtube.com/"
            )
        } else {
            emptyMap()
        }
    }

    suspend fun fetchHomeTracks(
        moodQuery: String? = null,
        limit: Int = 18
    ): List<UnifiedTrack> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                if (!moodQuery.isNullOrBlank()) {
                    return@coroutineScope searchSongs(moodQuery, limit)
                }
                val chartsDef = async { runCatching { youTube.browse("FEmusic_charts", null).getOrNull() }.getOrNull() }
                val homeDef = async { runCatching { youTube.browse("FEmusic_home", null).getOrNull() }.getOrNull() }
                val searchDef = async { runCatching { searchSongs("Top Hindi Bollywood Punjabi Hits", limit) }.getOrDefault(emptyList()) }

                val out = mutableListOf<UnifiedTrack>()
                chartsDef.await()?.items.orEmpty().forEach { section ->
                    section.items.forEach { item ->
                        when (item) {
                            is SongItem -> out.add(item.toUnifiedTrack())
                            is VideoItem -> out.add(item.toUnifiedTrack())
                            else -> {}
                        }
                    }
                }
                homeDef.await()?.items.orEmpty().forEach { section ->
                    section.items.forEach { item ->
                        when (item) {
                            is SongItem -> if (out.size < limit + 10) out.add(item.toUnifiedTrack())
                            else -> {}
                        }
                    }
                }
                out.addAll(searchDef.await())
                out.distinctBy { it.youtubeVideoId ?: it.id }.take(limit)
            }
        }.onFailure {
            Log.e(TAG, "SimpMusic home feed error: ${it.message}", it)
        }.getOrDefault(emptyList())
    }

    suspend fun searchSongs(query: String, limit: Int = 14): List<UnifiedTrack> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        runCatching {
            val songs = youTube.search(clean, SearchFilter.FILTER_SONG).getOrNull()?.items.orEmpty()
                .mapNotNull { item ->
                    when (item) {
                        is SongItem -> item.toUnifiedTrack()
                        is VideoItem -> item.toUnifiedTrack()
                        else -> null
                    }
                }
            if (songs.isNotEmpty()) return@runCatching songs.take(limit)
            youTube.search(clean, SearchFilter.FILTER_VIDEO).getOrNull()?.items.orEmpty()
                .mapNotNull { item ->
                    when (item) {
                        is VideoItem -> item.toUnifiedTrack()
                        is SongItem -> item.toUnifiedTrack()
                        else -> null
                    }
                }.take(limit)
        }.onFailure {
            Log.e(TAG, "SimpMusic search error for '$clean': ${it.message}", it)
        }.getOrDefault(emptyList())
    }

    suspend fun resolveAudioStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext null

        streamCache[cleanId]?.let { (ts, url) ->
            if (System.currentTimeMillis() - ts < STREAM_CACHE_TTL_MS && url.isNotBlank()) {
                return@withContext url
            }
        }

        val playerResult = youTube.player(cleanId).onFailure {
            Log.e(TAG, "SimpMusic player($cleanId) failed: ${it.message}", it)
        }.getOrNull() ?: return@withContext null

        val (directUrl, playerResponse, _) = playerResult
        val audioFormats = playerResponse.streamingData?.adaptiveFormats.orEmpty()
            .filter { it.url != null && it.mimeType.startsWith("audio/", ignoreCase = true) }
            .sortedByDescending { it.averageBitrate ?: it.bitrate }

        val muxedFallback = playerResponse.streamingData?.formats.orEmpty()
            .firstOrNull { it.url != null }?.url.orEmpty()

        val url = directUrl?.takeIf { it.isNotBlank() }
            ?: audioFormats.firstOrNull()?.url.orEmpty()
            ?: muxedFallback
            ?: playerResponse.streamingData?.hlsManifestUrl.orEmpty()

        if (url.isBlank()) return@withContext null

        streamCache[cleanId] = System.currentTimeMillis() to url
        Log.d(TAG, "Resolved $cleanId via SimpMusic (source=${youTube.getExtractSource(cleanId)})")
        url
    }

    suspend fun fetchTrackMetadata(videoId: String): UnifiedTrack = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        val match = runCatching { searchSongs(cleanId, 3) }.getOrDefault(emptyList())
            .firstOrNull { it.youtubeVideoId == cleanId }
        match ?: UnifiedTrack(
            id = "simp_$cleanId",
            title = "YouTube Track ($cleanId)",
            artist = "YouTube Music",
            source = MusicSourceType.YOUTUBE,
            sourceUrl = "https://music.youtube.com/watch?v=$cleanId",
            youtubeVideoId = cleanId
        )
    }

    suspend fun fetchLyrics(
        trackName: String,
        artistName: String = "",
        videoId: String? = null
    ): LyricsFetchResult? = withContext(Dispatchers.IO) {
        val key = "${trackName.lowercase()}|${artistName.lowercase()}|${videoId.orEmpty()}"
        lyricsCache[key]?.let { return@withContext it }

        // 1. Exact videoId lookup on SimpMusic Lyrics API
        if (!videoId.isNullOrBlank()) {
            val apiRes = runCatching { lyricsClient.getLyrics(videoId).getOrNull() }.getOrNull().orEmpty()
            val best = apiRes.firstOrNull { !it.syncedLyrics.isNullOrBlank() } ?: apiRes.firstOrNull()
            if (best != null) {
                val raw = best.syncedLyrics?.takeIf { it.isNotBlank() } ?: best.plainLyric.orEmpty()
                if (raw.isNotBlank()) {
                    val out = LyricsFetchResult(
                        lyrics = raw,
                        isSynced = !best.syncedLyrics.isNullOrBlank(),
                        source = "Synced Lyrics"
                    )
                    lyricsCache[key] = out
                    return@withContext out
                }
            }
        }

        // 2. Multi-source search (LRCLIB, KuGou, NetEase, lrc.red)
        val query = LyricsSearch(
            title = trackName.trim(),
            artist = artistName.trim(),
            durationSeconds = null,
            exact = false
        )
        val found = coroutineScope {
            val lrcDef = async { runCatching { lyricsClient.findLrclibLyrics(query).getOrNull() }.getOrNull() }
            val kuDef = async { runCatching { lyricsClient.findKuGouLyrics(query).getOrNull() }.getOrNull() }
            val neDef = async { runCatching { lyricsClient.findNetEaseLyrics(query).getOrNull() }.getOrNull() }
            val redDef = async { runCatching { lyricsClient.findLrcRedLyrics(query).getOrNull() }.getOrNull() }

            val candidates = listOfNotNull(
                lrcDef.await()?.firstOrNull()?.lyrics?.let { it to "LRCLIB" },
                kuDef.await()?.firstOrNull()?.lyrics?.let { it to "KuGou" },
                neDef.await()?.firstOrNull()?.lyrics?.let { it to "NetEase" },
                redDef.await()?.firstOrNull()?.lyrics?.let { it to "Synced Lyrics" }
            )
            candidates.firstNotNullOfOrNull { (lyr, src) -> lyr.toFetchResult(src)?.takeIf { it.isSynced } }
                ?: candidates.firstNotNullOfOrNull { (lyr, src) -> lyr.toFetchResult(src) }
        }

        if (found != null) lyricsCache[key] = found
        found
    }

    private fun Lyrics.toFetchResult(source: String): LyricsFetchResult? {
        val lines = lyrics?.lines.orEmpty()
        if (lines.isEmpty()) return null
        val isSynced = lyrics?.syncType.equals("LINE_SYNCED", ignoreCase = true) ||
            lines.any { (it.startTimeMs.toLongOrNull() ?: 0L) > 0L }
        val text = if (isSynced) {
            lines.mapNotNull { line ->
                val words = line.words.trim()
                if (words.isBlank()) null
                else {
                    val ms = (line.startTimeMs.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    val min = ms / 60_000L
                    val sec = (ms % 60_000L) / 1000L
                    val cs = (ms % 1000L) / 10L
                    String.format("[%02d:%02d.%02d]%s", min, sec, cs, words)
                }
            }.joinToString("\n")
        } else {
            lines.joinToString("\n") { it.words }
        }
        return if (text.isBlank()) null else LyricsFetchResult(text, isSynced, source)
    }

    private fun SongItem.toUnifiedTrack(): UnifiedTrack = UnifiedTrack(
        id = "simp_$id",
        title = title.trim(),
        artist = artists.joinToString(", ") { it.name }.ifBlank { "YouTube Music" },
        album = album?.name.orEmpty(),
        durationMs = ((duration ?: 0) * 1000L).coerceAtLeast(0L),
        streamUrl = "",
        source = MusicSourceType.YOUTUBE,
        sourceUrl = "https://music.youtube.com/watch?v=$id",
        youtubeVideoId = id,
        artworkUrl = thumbnail.replace(Regex("""=w\d+-h\d+"""), "=w544-h544")
    )

    private fun VideoItem.toUnifiedTrack(): UnifiedTrack = UnifiedTrack(
        id = "simp_$id",
        title = title.trim(),
        artist = artists.joinToString(", ") { it.name }.ifBlank { "YouTube" },
        album = album?.name.orEmpty(),
        durationMs = ((duration ?: 0) * 1000L).coerceAtLeast(0L),
        streamUrl = "",
        source = MusicSourceType.YOUTUBE,
        sourceUrl = "https://www.youtube.com/watch?v=$id",
        youtubeVideoId = id,
        artworkUrl = thumbnail.replace(Regex("""=w\d+-h\d+"""), "=w544-h544")
    )
}
