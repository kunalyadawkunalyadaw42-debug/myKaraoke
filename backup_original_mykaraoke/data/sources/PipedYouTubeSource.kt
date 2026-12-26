package com.mykaraoke.app.data.sources

import com.mykaraoke.app.data.importer.YouTubeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Multi-instance Piped + public YouTube search & audio stream resolver.
 * Falls back cleanly to embedded YouTubePlayerView via [youtubeVideoId] if direct stream extraction is unavailable.
 */
class PipedYouTubeSource(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {

    private val pipedInstances = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.tokhmi.xyz",
        "https://api.piped.private.coffee"
    )

    suspend fun search(query: String, appendKaraoke: Boolean = false, limit: Int = 10): List<UnifiedTrack> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return@withContext emptyList()
            val fullQuery = if (appendKaraoke && !trimmed.contains("karaoke", ignoreCase = true)) {
                "$trimmed karaoke instrumental"
            } else {
                trimmed
            }

            // 1. Try public YouTube HTML search (fast & reliable)
            val ytItems = YouTubeHelper.searchKaraokeVideos(fullQuery, appendKaraoke = false)
                .getOrNull().orEmpty()
            if (ytItems.isNotEmpty()) {
                return@withContext ytItems.take(limit).map { item ->
                    val (cleanTitle, cleanArtist) = splitTitleArtist(item.title, item.channel)
                    UnifiedTrack(
                        id = "yt_${item.videoId}",
                        title = cleanTitle,
                        artist = cleanArtist,
                        durationMs = parseDurationText(item.durationText),
                        streamUrl = "",
                        source = MusicSourceType.YOUTUBE,
                        sourceUrl = "https://www.youtube.com/watch?v=${item.videoId}",
                        youtubeVideoId = item.videoId,
                        artworkUrl = "https://i.ytimg.com/vi/${item.videoId}/hqdefault.jpg"
                    )
                }
            }

            // 2. Fallback to Piped search instances
            val encoded = URLEncoder.encode(fullQuery, "UTF-8")
            for (base in pipedInstances) {
                try {
                    val req = Request.Builder()
                        .url("$base/search?q=$encoded&filter=videos")
                        .header("User-Agent", "myKaraoke/1.0")
                        .get()
                        .build()
                    val body = client.newCall(req).execute().use { res ->
                        if (res.isSuccessful) res.body?.string() else null
                    } ?: continue
                    val items = JSONObject(body).optJSONArray("items") ?: continue
                    val tracks = mutableListOf<UnifiedTrack>()
                    for (i in 0 until minOf(items.length(), limit)) {
                        val obj = items.optJSONObject(i) ?: continue
                        val urlPath = obj.optString("url")
                        val vidId = urlPath.substringAfter("v=").substringBefore("&")
                        if (vidId.length != 11) continue
                        val rawTitle = obj.optString("title")
                        val uploader = obj.optString("uploaderName", "YouTube")
                        val (cleanTitle, cleanArtist) = splitTitleArtist(rawTitle, uploader)
                        tracks.add(
                            UnifiedTrack(
                                id = "yt_$vidId",
                                title = cleanTitle,
                                artist = cleanArtist,
                                durationMs = obj.optLong("duration", 0L) * 1000L,
                                streamUrl = "",
                                source = MusicSourceType.YOUTUBE,
                                sourceUrl = "https://www.youtube.com/watch?v=$vidId",
                                youtubeVideoId = vidId,
                                artworkUrl = obj.optString("thumbnail")
                                    .ifBlank { "https://i.ytimg.com/vi/$vidId/hqdefault.jpg" }
                            )
                        )
                    }
                    if (tracks.isNotEmpty()) return@withContext tracks
                } catch (_: Exception) {
                }
            }
            emptyList()
        }

    suspend fun resolveAudioStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        for (base in pipedInstances) {
            try {
                val req = Request.Builder()
                    .url("$base/streams/$videoId")
                    .header("User-Agent", "myKaraoke/1.0")
                    .get()
                    .build()
                val body = client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) res.body?.string() else null
                } ?: continue
                val json = JSONObject(body)
                val audioStreams = json.optJSONArray("audioStreams") ?: continue
                var bestUrl: String? = null
                var bestBitrate = -1
                for (i in 0 until audioStreams.length()) {
                    val st = audioStreams.optJSONObject(i) ?: continue
                    val url = st.optString("url")
                    if (!url.startsWith("http")) continue
                    val mime = st.optString("mimeType")
                    val bitrate = st.optInt("bitrate", 0)
                    // Prefer m4a/mp4 audio streams for best Media3 compatibility on Android 8.1
                    val score = bitrate + if (mime.contains("mp4", true)) 100_000 else 0
                    if (score > bestBitrate) {
                        bestBitrate = score
                        bestUrl = url
                    }
                }
                if (!bestUrl.isNullOrBlank()) return@withContext bestUrl
            } catch (_: Exception) {
            }
        }
        null
    }

    suspend fun fetchTrackMetadata(videoId: String): UnifiedTrack = withContext(Dispatchers.IO) {
        for (base in pipedInstances) {
            try {
                val req = Request.Builder()
                    .url("$base/streams/$videoId")
                    .header("User-Agent", "myKaraoke/1.0")
                    .get()
                    .build()
                val body = client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) res.body?.string() else null
                } ?: continue
                val json = JSONObject(body)
                val rawTitle = json.optString("title").trim()
                val uploader = json.optString("uploader").trim()
                if (rawTitle.isNotBlank()) {
                    val (cleanTitle, cleanArtist) = splitTitleArtist(rawTitle, uploader)
                    return@withContext UnifiedTrack(
                        id = "yt_$videoId",
                        title = cleanTitle,
                        artist = cleanArtist,
                        durationMs = json.optLong("duration", 0L) * 1000L,
                        streamUrl = "",
                        source = MusicSourceType.YOUTUBE,
                        sourceUrl = "https://www.youtube.com/watch?v=$videoId",
                        youtubeVideoId = videoId,
                        artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                    )
                }
            } catch (_: Exception) {
            }
        }
        // Fallback via YouTube oEmbed
        try {
            val oembedUrl = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json"
            val req = Request.Builder().url(oembedUrl).get().build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val obj = JSONObject(res.body?.string().orEmpty())
                    val rawTitle = obj.optString("title").trim()
                    val author = obj.optString("author_name").trim()
                    if (rawTitle.isNotBlank()) {
                        val (cleanTitle, cleanArtist) = splitTitleArtist(rawTitle, author)
                        return@withContext UnifiedTrack(
                            id = "yt_$videoId",
                            title = cleanTitle,
                            artist = cleanArtist,
                            source = MusicSourceType.YOUTUBE,
                            sourceUrl = "https://www.youtube.com/watch?v=$videoId",
                            youtubeVideoId = videoId,
                            artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }

        UnifiedTrack(
            id = "yt_$videoId",
            title = "YouTube Track ($videoId)",
            artist = "YouTube",
            source = MusicSourceType.YOUTUBE,
            sourceUrl = "https://www.youtube.com/watch?v=$videoId",
            youtubeVideoId = videoId,
            artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        )
    }

    private fun splitTitleArtist(rawTitle: String, channel: String): Pair<String, String> {
        val cleaned = rawTitle
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^\\]]*\\]"), " ")
            .replace(Regex("(?i)\\b(karaoke|instrumental|with lyrics|lyrics|hd|4k|official|video|audio)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val parts = cleaned.split(" - ", limit = 2)
        return if (parts.size == 2) {
            parts[1].trim().ifBlank { cleaned } to parts[0].trim().ifBlank { channel }
        } else {
            cleaned.ifBlank { rawTitle } to channel.replace("Karaoke", "", ignoreCase = true).trim().ifBlank { "YouTube" }
        }
    }

    private fun parseDurationText(text: String): Long {
        if (text.isBlank()) return 0L
        val parts = text.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> 0L
        }
    }
}
