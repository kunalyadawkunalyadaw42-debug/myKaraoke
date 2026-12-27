package com.mykaraoke.app.data

import android.content.Context
import android.webkit.CookieManager
import com.dotmelo.music.music.MusicTrack
import com.dotmelo.music.music.YouTubeNewPipeSource
import com.dotmelo.music.utils.NetClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest

enum class PlatformLikeStatus {
    LIKED,
    QUEUED,
    NEEDS_LOGIN
}

data class CrossPlatformLikeEntry(
    val trackId: String,
    val title: String,
    val artist: String,
    val youtubeVideoId: String = "",
    val spotifyUrl: String = "",
    val likedAtMs: Long = System.currentTimeMillis(),
    val statuses: Map<LinkedSource, PlatformLikeStatus> = emptyMap()
) {
    fun urlFor(source: LinkedSource): String {
        val enc = URLEncoder.encode("$title $artist".trim(), "UTF-8")
        return when (source) {
            LinkedSource.YOUTUBE -> {
                if (youtubeVideoId.isNotBlank()) "https://music.youtube.com/watch?v=$youtubeVideoId"
                else "https://music.youtube.com/search?q=$enc"
            }
            LinkedSource.SPOTIFY -> {
                if (spotifyUrl.isNotBlank()) spotifyUrl
                else "https://open.spotify.com/search/$enc"
            }
            LinkedSource.JIOSAAVN -> "https://www.jiosaavn.com/search/$enc"
            LinkedSource.APPLE_MUSIC -> "https://music.apple.com/in/search?term=$enc"
            LinkedSource.AUDIUS -> "https://audius.co/search/$enc"
            LinkedSource.AMAZON -> "https://music.amazon.in/search/$enc"
        }
    }
}

object CrossPlatformLikeSync {

    private const val PREFS = "mykaraoke_cross_likes_v1"
    private const val KEY_ENTRIES = "entries_json_v1"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private var loaded = false
    private val _entries = MutableStateFlow<List<CrossPlatformLikeEntry>>(emptyList())
    val entries: StateFlow<List<CrossPlatformLikeEntry>> = _entries.asStateFlow()

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null)
        _entries.value = parseEntries(raw)
    }

    suspend fun onTrackLiked(context: Context, track: MusicTrack): String = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        AccountTasteManager.ensureLoaded(context)

        var ytId = extractYoutubeId(track.youtubeUrl)
        if (ytId.isBlank() && track.id.startsWith("yt_")) {
            ytId = track.id.removePrefix("yt_").take(16)
        }
        val spUrl = when {
            track.permaUrl.contains("spotify.com", true) -> track.permaUrl
            track.id.startsWith("sp_") -> "https://open.spotify.com/track/${track.id.removePrefix("sp_")}"
            else -> ""
        }

        val accounts = AccountTasteManager.accounts.value
        val statuses = LinkedSource.entries.associateWith { src ->
            val st = accounts[src]
            if (st?.isConnected == true) PlatformLikeStatus.QUEUED else PlatformLikeStatus.NEEDS_LOGIN
        }.toMutableMap()

        var ytAutoLiked = false
        val ytCookies = getYouTubeCookies()
        if (ytCookies.isNotBlank() && hasSapisid(ytCookies)) {
            if (ytId.isBlank()) {
                val match = runCatching {
                    YouTubeNewPipeSource.searchSongs("${track.title} ${track.artist}", 1).firstOrNull()
                }.getOrNull()
                ytId = extractYoutubeId(match?.youtubeUrl.orEmpty())
            }
            if (ytId.isNotBlank()) {
                ytAutoLiked = likeYouTubeVideo(ytId, ytCookies)
                statuses[LinkedSource.YOUTUBE] = if (ytAutoLiked) {
                    PlatformLikeStatus.LIKED
                } else {
                    PlatformLikeStatus.QUEUED
                }
            }
        }

        val newEntry = CrossPlatformLikeEntry(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            youtubeVideoId = ytId,
            spotifyUrl = spUrl,
            likedAtMs = System.currentTimeMillis(),
            statuses = statuses
        )

        val updated = (listOf(newEntry) + _entries.value.filterNot { it.trackId == track.id }).take(100)
        _entries.value = updated
        saveEntries(context, updated)

        val connectedCount = accounts.values.count { it.isConnected }
        when {
            ytAutoLiked && connectedCount > 1 ->
                "Liked on YouTube + queued for ${connectedCount - 1} more platform(s)"
            ytAutoLiked ->
                "Liked on myKaraoke & YouTube Music!"
            connectedCount > 0 ->
                "Liked & queued for $connectedCount linked platform(s)"
            else ->
                "Added to Favorites (link accounts in Settings to sync)"
        }
    }

    fun onTrackUnliked(context: Context, trackId: String) {
        ensureLoaded(context)
        val updated = _entries.value.filterNot { it.trackId == trackId }
        _entries.value = updated
        saveEntries(context, updated)
    }

    fun markPlatformLiked(context: Context, trackId: String, source: LinkedSource) {
        ensureLoaded(context)
        val updated = _entries.value.map { entry ->
            if (entry.trackId == trackId) {
                val map = entry.statuses.toMutableMap()
                map[source] = PlatformLikeStatus.LIKED
                entry.copy(statuses = map)
            } else entry
        }
        _entries.value = updated
        saveEntries(context, updated)
    }

    fun getPendingCount(): Int {
        return _entries.value.sumOf { entry ->
            entry.statuses.values.count { it == PlatformLikeStatus.QUEUED }
        }
    }

    /**
     * Real YouTube Music InnerTube `like/like` call using the user's own WebView SAPISID cookie.
     */
    private fun likeYouTubeVideo(videoId: String, cookieStr: String): Boolean {
        return runCatching {
            val sapisid = extractCookieValue(cookieStr, "__Secure-3PAPISID")
                .ifBlank { extractCookieValue(cookieStr, "SAPISID") }
            if (sapisid.isBlank()) return@runCatching false

            val origin = "https://music.youtube.com"
            val authHeader = computeSapisidHash(sapisid, origin)
            val bodyJson = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20250101.01.00")
                        put("hl", "en")
                    })
                })
                put("target", JSONObject().apply {
                    put("videoId", videoId)
                })
            }.toString()

            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/like/like?prettyPrint=false")
                .header("User-Agent", UA)
                .header("Origin", origin)
                .header("Referer", "$origin/")
                .header("Cookie", cookieStr)
                .header("Authorization", authHeader)
                .header("X-Origin", origin)
                .header("Content-Type", "application/json")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            NetClient.httpClient.newCall(req).execute().use { resp ->
                resp.isSuccessful
            }
        }.getOrDefault(false)
    }

    internal fun computeSapisidHash(sapisid: String, origin: String): String {
        val ts = System.currentTimeMillis() / 1000L
        val payload = "$ts $sapisid $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(payload.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$hex"
    }

    internal fun getYouTubeCookies(): String {
        return runCatching {
            val cm = CookieManager.getInstance()
            val c1 = cm.getCookie("https://music.youtube.com").orEmpty()
            val c2 = cm.getCookie("https://www.youtube.com").orEmpty()
            mergeCookies(c1, c2)
        }.getOrDefault("")
    }

    internal fun hasSapisid(cookieStr: String): Boolean {
        return cookieStr.contains("SAPISID=", ignoreCase = true) ||
            cookieStr.contains("__Secure-3PAPISID=", ignoreCase = true)
    }

    internal fun extractCookieValue(cookieStr: String, name: String): String {
        cookieStr.split(";").forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0 && trimmed.substring(0, eq).equals(name, ignoreCase = true)) {
                return trimmed.substring(eq + 1).trim()
            }
        }
        return ""
    }

    private fun mergeCookies(a: String, b: String): String {
        val map = linkedMapOf<String, String>()
        listOf(a, b).forEach { raw ->
            raw.split(";").forEach { part ->
                val t = part.trim()
                val eq = t.indexOf('=')
                if (eq > 0) {
                    val k = t.substring(0, eq).trim()
                    val v = t.substring(eq + 1).trim()
                    if (k.isNotBlank() && v.isNotBlank()) map[k] = v
                }
            }
        }
        return map.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun extractYoutubeId(url: String): String {
        if (url.isBlank()) return ""
        return Regex("""(?:v=|youtu\.be/|shorts/)([A-Za-z0-9_-]{6,15})""").find(url)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun saveEntries(context: Context, list: List<CrossPlatformLikeEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            val stObj = JSONObject()
            e.statuses.forEach { (src, st) -> stObj.put(src.id, st.name) }
            arr.put(JSONObject().apply {
                put("id", e.trackId)
                put("title", e.title)
                put("artist", e.artist)
                put("ytId", e.youtubeVideoId)
                put("spUrl", e.spotifyUrl)
                put("ts", e.likedAtMs)
                put("statuses", stObj)
            })
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    private fun parseEntries(raw: String?): List<CrossPlatformLikeEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val stObj = o.optJSONObject("statuses")
                    val map = LinkedSource.entries.associateWith { src ->
                        val name = stObj?.optString(src.id).orEmpty()
                        runCatching { PlatformLikeStatus.valueOf(name) }
                            .getOrDefault(PlatformLikeStatus.NEEDS_LOGIN)
                    }
                    add(
                        CrossPlatformLikeEntry(
                            trackId = o.optString("id"),
                            title = o.optString("title"),
                            artist = o.optString("artist"),
                            youtubeVideoId = o.optString("ytId"),
                            spotifyUrl = o.optString("spUrl"),
                            likedAtMs = o.optLong("ts", 0L),
                            statuses = map
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
