package com.mykaraoke.app.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LyricsFetchResult(
    val lyrics: String,
    val isSynced: Boolean,
    val source: String
)

class LrclibClient(
    private val client: OkHttpClient = defaultClient()
) {

    suspend fun fetchLyrics(trackName: String, artistName: String = ""): LyricsFetchResult? =
        withContext(Dispatchers.IO) {
            val cleanTitle = cleanTitle(trackName)
            val cleanArtist = cleanArtist(artistName)
            if (cleanTitle.isBlank()) return@withContext null

            // 0. Try SimpMusic multi-provider lyrics (SimpMusic API, LRCLIB, KuGou, NetEase, lrc.red)
            val simp = runCatching {
                com.mykaraoke.app.data.sources.SimpMusicCatalogSource.fetchLyrics(cleanTitle, cleanArtist)
            }.getOrNull()
            if (simp != null) return@withContext simp

            // 1. Primary exact lookup via /api/get?track_name=...&artist_name=...
            if (cleanArtist.isNotBlank()) {
                val direct = queryExactEndpoint(cleanTitle, cleanArtist)
                if (direct != null) return@withContext direct
            }

            // 2. Fallback search via /api/search?q=...
            val combinedQuery = listOf(cleanArtist, cleanTitle)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            querySearchEndpoint(combinedQuery)
        }

    private fun queryExactEndpoint(trackName: String, artistName: String): LyricsFetchResult? {
        return try {
            val url = "https://lrclib.net/api/get?track_name=${encode(trackName)}&artist_name=${encode(artistName)}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank()) return null
                val json = JSONObject(body)
                extractFromJsonObject(json)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun querySearchEndpoint(query: String): LyricsFetchResult? {
        return try {
            val url = "https://lrclib.net/api/search?q=${encode(query)}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank()) return null
                val array = JSONArray(body)
                var plainFallback: LyricsFetchResult? = null
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val parsed = extractFromJsonObject(item) ?: continue
                    if (parsed.isSynced) return parsed
                    if (plainFallback == null) plainFallback = parsed
                }
                plainFallback
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractFromJsonObject(obj: JSONObject): LyricsFetchResult? {
        val synced = obj.optString("syncedLyrics", "").trim()
        if (synced.isNotEmpty() && synced != "null") {
            return LyricsFetchResult(lyrics = synced, isSynced = true, source = "LRCLIB")
        }
        val plain = obj.optString("plainLyrics", "").trim()
        if (plain.isNotEmpty() && plain != "null") {
            return LyricsFetchResult(lyrics = plain, isSynced = false, source = "LRCLIB (plain)")
        }
        return null
    }

    private fun cleanTitle(raw: String): String {
        var cleaned = raw
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^\\]]*\\]"), " ")
            .replace(Regex("\\{[^}]*\\}"), " ")

        val noiseWords = listOf(
            "karaoke", "instrumental", "lyrics", "lyric", "official video",
            "official music video", "official audio", "official", "full song",
            "hd", "4k", "remix", "audio", "video", "with lyrics", "cover"
        )
        for (word in noiseWords) {
            cleaned = cleaned.replace(Regex("(?i)\\b${Regex.escape(word)}\\b"), " ")
        }
        return cleaned.replace(Regex("[|_\\-:]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun cleanArtist(raw: String): String {
        val cleaned = raw.replace(Regex("(?i)\\btopic\\b"), "").trim()
        return if (cleaned.equals("Unknown Artist", ignoreCase = true)) "" else cleaned
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        private const val USER_AGENT = "MyKaraoke/1.0 (Android; F-Droid compatible)"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }
}
