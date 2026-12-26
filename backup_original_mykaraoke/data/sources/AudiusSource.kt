package com.mykaraoke.app.data.sources

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Fetches free, open-catalog music tracks & audio streams from the public Audius Discovery API
 * (no API key or login required).
 */
class AudiusSource(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {

    @Volatile
    private var cachedHost: String? = null

    suspend fun getTrending(genre: String? = null, limit: Int = 10): List<UnifiedTrack> =
        withContext(Dispatchers.IO) {
            try {
                val host = resolveDiscoveryHost()
                val genreParam = if (!genre.isNullOrBlank()) {
                    "&genre=${URLEncoder.encode(genre, "UTF-8")}"
                } else ""
                val url = "$host/v1/tracks/trending?app_name=myKaraoke$genreParam&limit=$limit"
                fetchTrackArray(host, url)
            } catch (_: Exception) {
                emptyList()
            }
        }

    suspend fun search(query: String, limit: Int = 10): List<UnifiedTrack> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            try {
                val host = resolveDiscoveryHost()
                val encoded = URLEncoder.encode(query, "UTF-8")
                val url = "$host/v1/tracks/search?query=$encoded&app_name=myKaraoke&limit=$limit"
                fetchTrackArray(host, url)
            } catch (_: Exception) {
                emptyList()
            }
        }

    private fun resolveDiscoveryHost(): String {
        cachedHost?.let { return it }
        val resolved = try {
            val req = Request.Builder()
                .url("https://api.audius.co")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                val data = JSONObject(body).optJSONArray("data")
                data?.optString(0)?.takeIf { it.startsWith("http") }
            }
        } catch (_: Exception) {
            null
        }
        return (resolved ?: "https://discoveryprovider.audius.co").also { cachedHost = it }
    }

    private fun fetchTrackArray(host: String, url: String): List<UnifiedTrack> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "myKaraoke/1.0")
            .get()
            .build()
        val body = client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return emptyList()
            res.body?.string().orEmpty()
        }
        val data: JSONArray = JSONObject(body).optJSONArray("data") ?: return emptyList()
        val result = mutableListOf<UnifiedTrack>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val id = item.optString("id")
            val title = item.optString("title").trim()
            if (id.isBlank() || title.isBlank()) continue
            val user = item.optJSONObject("user")
            val artist = user?.optString("name")?.trim().orEmpty().ifBlank { "Audius Artist" }
            val durationSec = item.optLong("duration", 0L)
            val artwork = item.optJSONObject("artwork")?.optString("480x480")
                ?: item.optJSONObject("artwork")?.optString("150x150")
                ?: ""
            val streamUrl = "$host/v1/tracks/$id/stream?app_name=myKaraoke"
            val permalink = item.optString("permalink")
            val fullUrl = if (permalink.startsWith("/")) "https://audius.co$permalink" else permalink

            result.add(
                UnifiedTrack(
                    id = "audius_$id",
                    title = title,
                    artist = artist,
                    album = item.optString("mood").ifBlank { item.optString("genre") },
                    durationMs = durationSec * 1000L,
                    streamUrl = streamUrl,
                    source = MusicSourceType.AUDIUS,
                    sourceUrl = fullUrl,
                    artworkUrl = artwork
                )
            )
        }
        return result
    }
}
