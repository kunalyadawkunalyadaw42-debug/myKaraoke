package com.mykaraoke.app.data.sources

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class JioSaavnSource(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {

    suspend fun getTrendingOrQuery(query: String, limit: Int = 12): List<UnifiedTrack> =
        withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val url = "https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&cc=in&includeMetaTags=1&q=$encoded&n=$limit"
                val body = executeGet(url) ?: return@withContext emptyList()
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: return@withContext emptyList()
                parseSongArray(results)
            } catch (_: Exception) {
                emptyList()
            }
        }

    suspend fun importFromUrl(url: String): List<UnifiedTrack> = withContext(Dispatchers.IO) {
        try {
            val token = url.substringAfterLast("/").substringBefore("?").trim()
            if (token.isBlank()) return@withContext emptyList()
            val type = when {
                url.contains("/song/", ignoreCase = true) -> "song"
                url.contains("/album/", ignoreCase = true) -> "album"
                url.contains("/featured/", ignoreCase = true) ||
                    url.contains("/playlist/", ignoreCase = true) -> "playlist"
                else -> "song"
            }
            val apiUrl = "https://www.jiosaavn.com/api.php?__call=webapi.get&token=$token&type=$type&includeMetaTags=0&ctx=web6dot0&api_version=4&_format=json&_marker=0"
            val body = executeGet(apiUrl) ?: return@withContext emptyList()
            val json = JSONObject(body)
            val songs = json.optJSONArray("songs")
                ?: json.optJSONArray("list")
                ?: JSONArray().apply {
                    if (json.has("title") || json.has("song")) put(json)
                }
            parseSongArray(songs)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseSongArray(array: JSONArray): List<UnifiedTrack> {
        val list = mutableListOf<UnifiedTrack>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { "js_$i" }
            val title = decodeEntities(
                obj.optString("song").ifBlank { obj.optString("title") }
            ).trim()
            if (title.isBlank()) continue

            val moreInfo = obj.optJSONObject("more_info")
            val artist = decodeEntities(
                obj.optString("primary_artists")
                    .ifBlank { obj.optString("singers") }
                    .ifBlank { moreInfo?.optString("music").orEmpty() }
                    .ifBlank { obj.optString("subtitle") }
            ).trim().ifBlank { "JioSaavn Artist" }

            val album = decodeEntities(
                obj.optString("album").ifBlank { moreInfo?.optString("album").orEmpty() }
            ).trim()

            val durationSec = obj.optString("duration")
                .ifBlank { moreInfo?.optString("duration").orEmpty() }
                .toLongOrNull() ?: 0L

            val encryptedUrl = obj.optString("encrypted_media_url")
                .ifBlank { moreInfo?.optString("encrypted_media_url").orEmpty() }
            val decryptedUrl = decryptMediaUrl(encryptedUrl)
                ?: obj.optString("media_preview_url").takeIf { it.startsWith("http") }
                ?: continue

            val artwork = obj.optString("image").replace("150x150", "500x500")
            val permaUrl = obj.optString("perma_url")

            list.add(
                UnifiedTrack(
                    id = "jiosaavn_$id",
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durationSec * 1000L,
                    streamUrl = decryptedUrl,
                    source = MusicSourceType.JIOSAAVN,
                    sourceUrl = permaUrl,
                    artworkUrl = artwork
                )
            )
        }
        return list
    }

    private fun executeGet(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.string()
        }
    }

    private fun decryptMediaUrl(encrypted: String): String? {
        if (encrypted.isBlank()) return null
        return try {
            val decoded = Base64.decode(encrypted, Base64.DEFAULT)
            val keySpec = SecretKeySpec("38346591".toByteArray(Charsets.UTF_8), "DES")
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec)
            val decrypted = String(cipher.doFinal(decoded), Charsets.UTF_8)
                .replace("_96.mp4", "_160.mp4")
                .replace("http://", "https://")
            decrypted.takeIf { it.startsWith("http") }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeEntities(raw: String): String = raw
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&#039;", "'")
        .replace("&#x27;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}
