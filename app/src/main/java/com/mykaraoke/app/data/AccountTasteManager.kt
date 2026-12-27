package com.mykaraoke.app.data

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import com.dotmelo.music.music.MusicLibraryStore
import com.dotmelo.music.music.MusicPlayerController
import com.dotmelo.music.music.MusicRepository
import com.dotmelo.music.music.MusicSourceFilter
import com.dotmelo.music.music.MusicTrack
import com.dotmelo.music.music.SpotifySource
import com.dotmelo.music.music.YouTubeNewPipeSource
import com.dotmelo.music.utils.NetClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class LinkedSource(
    val id: String,
    val label: String,
    val loginUrl: String,
    val cookieDomain: String,
    val placeholder: String,
    val hint: String,
    val sourceFilter: MusicSourceFilter,
    private val authCookieKeys: List<String>
) {
    YOUTUBE(
        id = "youtube",
        label = "YouTube / YT Music",
        loginUrl = "https://music.youtube.com/",
        cookieDomain = "https://www.youtube.com",
        placeholder = "Playlist URL (list=...) or @handle / favorite artist",
        hint = "Sign in to sync Liked Music (LL), or paste any playlist URL / favorite artists.",
        sourceFilter = MusicSourceFilter.YOUTUBE,
        authCookieKeys = listOf("SAPISID=", "__Secure-3PSID=", "SID=")
    ),
    SPOTIFY(
        id = "spotify",
        label = "Spotify",
        loginUrl = "https://open.spotify.com/",
        cookieDomain = "https://open.spotify.com",
        placeholder = "Spotify playlist URL or favorite artist/mood",
        hint = "Sign in to link your account, or paste a public playlist link to import songs.",
        sourceFilter = MusicSourceFilter.SPOTIFY,
        authCookieKeys = listOf("sp_dc=")
    ),
    JIOSAAVN(
        id = "jiosaavn",
        label = "JioSaavn",
        loginUrl = "https://www.jiosaavn.com/",
        cookieDomain = "https://www.jiosaavn.com",
        placeholder = "JioSaavn playlist link or favorite singer/mood",
        hint = "Sign in or paste your favorite JioSaavn playlist / singer names.",
        sourceFilter = MusicSourceFilter.JIOSAAVN,
        authCookieKeys = listOf("AT=", "L=", "jiosaavn_session")
    ),
    APPLE_MUSIC(
        id = "apple",
        label = "Apple Music",
        loginUrl = "https://music.apple.com/",
        cookieDomain = "https://music.apple.com",
        placeholder = "Favorite artists, genres, or playlist name",
        hint = "Sign in to Apple Music or enter your favorite artists to tune recommendations.",
        sourceFilter = MusicSourceFilter.APPLE_MUSIC,
        authCookieKeys = listOf("media-user-token=", "mz_at0=", "itspod=")
    ),
    AUDIUS(
        id = "audius",
        label = "Audius",
        loginUrl = "https://audius.co/",
        cookieDomain = "https://audius.co",
        placeholder = "Audius @handle or favorite artist/genre",
        hint = "Sign in or enter an Audius handle / genre to pull matching tracks.",
        sourceFilter = MusicSourceFilter.AUDIUS,
        authCookieKeys = listOf("audius", "session=", "auth_token")
    ),
    AMAZON(
        id = "amazon",
        label = "Amazon Music",
        loginUrl = "https://music.amazon.in/",
        cookieDomain = "https://music.amazon.in",
        placeholder = "Favorite artists, playlists, or mood keywords",
        hint = "Sign in to Amazon Music or add your favorite artists for recommendations.",
        sourceFilter = MusicSourceFilter.AMAZON,
        authCookieKeys = listOf("at-acbin=", "sess-at-acbin=", "at-main=", "x-main=")
    );

    fun hasAuthCookie(cookieString: String): Boolean {
        if (cookieString.isBlank()) return false
        return authCookieKeys.any { key -> cookieString.contains(key, ignoreCase = true) }
    }
}

data class LinkedAccountState(
    val source: LinkedSource,
    val accountIdOrUrl: String = "",
    val isWebSignedIn: Boolean = false,
    val syncedTrackCount: Int = 0,
    val lastSyncedAtMs: Long = 0L,
    val learnedArtists: List<String> = emptyList()
) {
    val isConnected: Boolean
        get() = isWebSignedIn || accountIdOrUrl.isNotBlank() || syncedTrackCount > 0
}

data class AccountSyncResult(
    val source: LinkedSource,
    val tracks: List<MusicTrack>,
    val learnedArtists: List<String>,
    val message: String
)

object AccountTasteManager {

    private const val PREFS = "mykaraoke_linked_accounts_v1"
    private const val KEY_SYNC_TO_FAVS = "sync_to_favorites"
    private const val KEY_STATE_PREFIX = "src_state_"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private var loaded = false
    private val _accounts = MutableStateFlow<Map<LinkedSource, LinkedAccountState>>(
        LinkedSource.entries.associateWith { LinkedAccountState(it) }
    )
    val accounts: StateFlow<Map<LinkedSource, LinkedAccountState>> = _accounts.asStateFlow()

    private val _syncToFavorites = MutableStateFlow(false)
    val syncToFavorites: StateFlow<Boolean> = _syncToFavorites.asStateFlow()

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) {
            refreshCookieStatuses()
            return
        }
        loaded = true
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _syncToFavorites.value = p.getBoolean(KEY_SYNC_TO_FAVS, false)
        val map = LinkedSource.entries.associateWith { src ->
            val raw = p.getString(KEY_STATE_PREFIX + src.id, null)
            val parsed = parseState(src, raw)
            parsed.copy(isWebSignedIn = parsed.isWebSignedIn || hasWebLoginCookie(src))
        }
        _accounts.value = map
    }

    fun setSyncToFavorites(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        _syncToFavorites.value = enabled
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SYNC_TO_FAVS, enabled).apply()
    }

    fun saveAccountInput(context: Context, source: LinkedSource, input: String) {
        ensureLoaded(context)
        val current = _accounts.value[source] ?: LinkedAccountState(source)
        val updated = current.copy(
            accountIdOrUrl = input.trim(),
            isWebSignedIn = current.isWebSignedIn || hasWebLoginCookie(source)
        )
        persistState(context, updated)
    }

    fun markWebLoginUpdated(context: Context, source: LinkedSource, signedInHint: Boolean = false) {
        ensureLoaded(context)
        val current = _accounts.value[source] ?: LinkedAccountState(source)
        val hasCookie = hasWebLoginCookie(source)
        val updated = current.copy(isWebSignedIn = hasCookie || signedInHint)
        persistState(context, updated)
    }

    fun refreshCookieStatuses() {
        val current = _accounts.value
        val updated = current.mapValues { (src, st) ->
            val hasCookie = hasWebLoginCookie(src)
            if (hasCookie && !st.isWebSignedIn) st.copy(isWebSignedIn = true) else st
        }
        _accounts.value = updated
    }

    fun disconnectSource(context: Context, source: LinkedSource) {
        ensureLoaded(context)
        clearCookiesFor(source.cookieDomain)
        if (source == LinkedSource.YOUTUBE) {
            clearCookiesFor("https://music.youtube.com")
        }
        val cleared = LinkedAccountState(source)
        persistState(context, cleared)
    }

    fun getTopTasteArtists(context: Context, maxCount: Int = 8): List<String> {
        ensureLoaded(context)
        val counts = linkedMapOf<String, Int>()

        // 1. Artists learned from linked accounts
        _accounts.value.values.forEach { st ->
            st.learnedArtists.forEach { a ->
                val clean = a.trim()
                if (clean.length >= 2 && !clean.equals("Various Artists", true) && !clean.equals("Spotify Artist", true)) {
                    counts[clean] = (counts[clean] ?: 0) + 3
                }
            }
            if (st.accountIdOrUrl.isNotBlank() && !st.accountIdOrUrl.startsWith("http", true) && !st.accountIdOrUrl.startsWith("@")) {
                st.accountIdOrUrl.split(",", ";").map { it.trim() }.filter { it.length >= 2 }.forEach { term ->
                    counts[term] = (counts[term] ?: 0) + 2
                }
            }
        }

        // 2. Artists from on-device listening history & liked tracks
        runCatching {
            val stats = MusicLibraryStore.getListeningStats(context)
            stats.topArtists.take(6).forEach { (artist, plays) ->
                if (artist.length >= 2) counts[artist] = (counts[artist] ?: 0) + plays.coerceAtLeast(1)
            }
        }
        runCatching {
            MusicPlayerController.getLikedTracks(context).take(20).forEach { tr ->
                val mainArtist = tr.artist.substringBefore(",").trim()
                if (mainArtist.length >= 2) counts[mainArtist] = (counts[mainArtist] ?: 0) + 2
            }
        }

        return counts.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(maxCount)
    }

    fun getConnectedCount(context: Context): Int {
        ensureLoaded(context)
        return _accounts.value.values.count { it.isConnected }
    }

    suspend fun syncSource(context: Context, source: LinkedSource): AccountSyncResult = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        val state = _accounts.value[source] ?: LinkedAccountState(source)
        val input = state.accountIdOrUrl.trim()
        val cookieStr = runCatching {
            CookieManager.getInstance().getCookie(source.cookieDomain).orEmpty()
        }.getOrDefault("")
        val isSignedIn = state.isWebSignedIn || source.hasAuthCookie(cookieStr)

        val tracks: List<MusicTrack> = when (source) {
            LinkedSource.YOUTUBE -> syncYouTube(input, isSignedIn, cookieStr)
            LinkedSource.SPOTIFY -> syncSpotify(input)
            LinkedSource.JIOSAAVN -> syncCatalogSource(input, MusicSourceFilter.JIOSAAVN, "jiosaavn.com")
            LinkedSource.APPLE_MUSIC -> syncCatalogSource(input, MusicSourceFilter.APPLE_MUSIC, "music.apple.com")
            LinkedSource.AUDIUS -> syncCatalogSource(input, MusicSourceFilter.AUDIUS, "audius.co")
            LinkedSource.AMAZON -> syncCatalogSource(input, MusicSourceFilter.AMAZON, "music.amazon")
        }.distinctBy { it.id }.take(35)

        val learnedArtists = tracks
            .map { it.artist.substringBefore(",").substringBefore("•").trim() }
            .filter {
                it.length >= 2 &&
                    !it.equals("YouTube", true) &&
                    !it.equals("Spotify Artist", true) &&
                    !it.equals("Various Artists", true)
            }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(10)

        if (tracks.isNotEmpty()) {
            // Save into a dedicated synced playlist in Library
            val playlistName = "${source.label} Taste"
            val existing = MusicLibraryStore.getPlaylists(context).firstOrNull { it.name.equals(playlistName, true) }
            val pl = existing ?: MusicLibraryStore.createPlaylist(context, playlistName)
            tracks.forEach { tr ->
                MusicLibraryStore.addTrackToPlaylist(context, pl.id, tr)
            }

            if (_syncToFavorites.value) {
                val likedIds = MusicPlayerController.state.value.likedIds
                tracks.take(15).forEach { tr ->
                    if (!likedIds.contains(tr.id)) {
                        runCatching { MusicPlayerController.toggleLike(context, tr) }
                    }
                }
            }
        }

        val updated = state.copy(
            isWebSignedIn = isSignedIn,
            syncedTrackCount = if (tracks.isNotEmpty()) tracks.size else state.syncedTrackCount,
            lastSyncedAtMs = if (tracks.isNotEmpty()) System.currentTimeMillis() else state.lastSyncedAtMs,
            learnedArtists = if (learnedArtists.isNotEmpty()) learnedArtists else state.learnedArtists
        )
        persistState(context, updated)

        val msg = when {
            tracks.isNotEmpty() -> "Synced ${tracks.size} songs from ${source.label}!"
            isSignedIn && input.isBlank() -> "${source.label} linked! Paste a public playlist URL or favorite artists to import songs."
            input.isBlank() -> "Enter a playlist URL, @handle, or favorite artist for ${source.label}."
            else -> "No tracks found yet for ${source.label}. Check the link or sign in first."
        }
        AccountSyncResult(source, tracks, learnedArtists, msg)
    }

    private suspend fun syncSpotify(input: String): List<MusicTrack> {
        if (input.isBlank()) return emptyList()
        SpotifySource.extractSpotifyPlaylistId(input)?.let { plId ->
            val (_, list) = SpotifySource.fetchPlaylistTracks(plId)
            if (list.isNotEmpty()) return list
        }
        SpotifySource.extractSpotifyTrackId(input)?.let { trId ->
            SpotifySource.fetchTrackById(trId)?.let { return listOf(it) }
        }
        val query = extractQueryTerms(input)
        return if (query.isNotBlank()) {
            MusicRepository.searchTracks(query, limit = 20, filter = MusicSourceFilter.SPOTIFY)
        } else emptyList()
    }

    private suspend fun syncYouTube(input: String, isSignedIn: Boolean, cookieStr: String): List<MusicTrack> {
        val listId = extractYouTubePlaylistId(input)
        if (listId != null) {
            val plTracks = fetchYouTubePlaylistTracks(listId, cookieStr)
            if (plTracks.isNotEmpty()) return plTracks
        }
        if (isSignedIn && cookieStr.isNotBlank() && listId == null) {
            // Try user's Liked Music playlist (LL) using their WebView login cookies
            val likedTracks = fetchYouTubePlaylistTracks("LL", cookieStr)
            if (likedTracks.isNotEmpty()) return likedTracks
        }
        val query = extractQueryTerms(input)
        return if (query.isNotBlank()) {
            runCatching { YouTubeNewPipeSource.searchSongs(query, 20) }.getOrDefault(emptyList())
        } else emptyList()
    }

    private suspend fun syncCatalogSource(
        input: String,
        filter: MusicSourceFilter,
        domainHint: String
    ): List<MusicTrack> {
        if (input.isBlank()) return emptyList()
        val query = if (input.contains(domainHint, ignoreCase = true)) {
            input.substringBefore("?").trimEnd('/').substringAfterLast('/').replace('-', ' ').replace('_', ' ').trim()
        } else {
            extractQueryTerms(input)
        }
        if (query.isBlank()) return emptyList()
        return runCatching {
            MusicRepository.searchTracks(query, limit = 20, filter = filter)
        }.getOrDefault(emptyList())
    }

    private fun extractQueryTerms(input: String): String {
        val trimmed = input.trim()
        if (trimmed.startsWith("http", ignoreCase = true)) {
            return runCatching {
                val uri = Uri.parse(trimmed)
                uri.lastPathSegment.orEmpty().replace('-', ' ').replace('_', ' ').trim()
            }.getOrDefault("")
        }
        return trimmed.removePrefix("@").split(",", ";").firstOrNull()?.trim().orEmpty()
    }

    private fun extractYouTubePlaylistId(input: String): String? {
        if (input.isBlank()) return null
        val match = Regex("""[?&]list=([A-Za-z0-9_-]+)""").find(input)
        if (match != null) return match.groupValues[1]
        if (input.matches(Regex("""^(PL|LL|OLAK5uy_|RD)[A-Za-z0-9_-]{2,}$"""))) return input
        return null
    }

    private fun fetchYouTubePlaylistTracks(playlistId: String, cookieStr: String): List<MusicTrack> {
        return runCatching {
            val url = "https://www.youtube.com/playlist?list=$playlistId"
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .header("Accept-Language", "en-US,en;q=0.9")
            if (cookieStr.isNotBlank()) {
                reqBuilder.header("Cookie", cookieStr)
            }
            val html = NetClient.httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string().orEmpty()
            }
            val jsonStr = extractYtInitialDataJson(html) ?: return@runCatching emptyList()
            val out = ArrayList<MusicTrack>()
            collectPlaylistVideos(JSONObject(jsonStr), out, maxItems = 35)
            out
        }.getOrDefault(emptyList())
    }

    private fun extractYtInitialDataJson(html: String): String? {
        val markers = listOf("var ytInitialData = ", "window[\"ytInitialData\"] = ")
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx >= 0) {
                val start = idx + marker.length
                val end = html.indexOf(";</script>", start)
                if (end > start) return html.substring(start, end).trim()
            }
        }
        return null
    }

    private fun collectPlaylistVideos(node: Any?, out: MutableList<MusicTrack>, maxItems: Int) {
        if (node == null || out.size >= maxItems) return
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("playlistVideoRenderer")
                if (renderer != null) {
                    val videoId = renderer.optString("videoId")
                    if (videoId.length >= 6) {
                        val title = readText(renderer.optJSONObject("title"))
                        val artist = readText(renderer.optJSONObject("shortBylineText"))
                            .ifBlank { "YouTube Music" }
                        val lenSec = renderer.optString("lengthSeconds").toIntOrNull() ?: 0
                        if (title.isNotBlank()) {
                            out.add(
                                MusicTrack(
                                    id = "yt_$videoId",
                                    title = title,
                                    artist = artist,
                                    durationSec = lenSec,
                                    imageUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                                    youtubeUrl = "https://www.youtube.com/watch?v=$videoId",
                                    sourceTag = "YT SYNC"
                                )
                            )
                        }
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < maxItems) {
                    collectPlaylistVideos(node.opt(keys.next()), out, maxItems)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= maxItems) break
                    collectPlaylistVideos(node.opt(i), out, maxItems)
                }
            }
        }
    }

    private fun readText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple.trim()
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim()
    }

    private fun hasWebLoginCookie(source: LinkedSource): Boolean {
        return runCatching {
            val cm = CookieManager.getInstance()
            val c1 = cm.getCookie(source.cookieDomain).orEmpty()
            val c2 = if (source == LinkedSource.YOUTUBE) cm.getCookie("https://music.youtube.com").orEmpty() else ""
            source.hasAuthCookie("$c1; $c2")
        }.getOrDefault(false)
    }

    private fun clearCookiesFor(domainUrl: String) {
        runCatching {
            val cm = CookieManager.getInstance()
            val cookieStr = cm.getCookie(domainUrl).orEmpty()
            cookieStr.split(";").forEach { part ->
                val name = part.substringBefore("=").trim()
                if (name.isNotBlank()) {
                    cm.setCookie(domainUrl, "$name=; Max-Age=0; path=/")
                }
            }
            cm.flush()
        }
    }

    private fun persistState(context: Context, state: LinkedAccountState) {
        val updated = _accounts.value.toMutableMap()
        updated[state.source] = state
        _accounts.value = updated
        val json = JSONObject().apply {
            put("input", state.accountIdOrUrl)
            put("webSignedIn", state.isWebSignedIn)
            put("syncedCount", state.syncedTrackCount)
            put("lastSync", state.lastSyncedAtMs)
            put("artists", JSONArray(state.learnedArtists))
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE_PREFIX + state.source.id, json.toString())
            .apply()
    }

    private fun parseState(source: LinkedSource, raw: String?): LinkedAccountState {
        if (raw.isNullOrBlank()) return LinkedAccountState(source)
        return runCatching {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("artists")
            val artists = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val a = arr.optString(i).trim()
                        if (a.isNotBlank()) add(a)
                    }
                }
            }
            LinkedAccountState(
                source = source,
                accountIdOrUrl = o.optString("input"),
                isWebSignedIn = o.optBoolean("webSignedIn", false),
                syncedTrackCount = o.optInt("syncedCount", 0),
                lastSyncedAtMs = o.optLong("lastSync", 0L),
                learnedArtists = artists
            )
        }.getOrDefault(LinkedAccountState(source))
    }

    fun formatLastSync(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val diffMin = ((System.currentTimeMillis() - epochMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1L -> "just now"
            diffMin < 60L -> "${diffMin}m ago"
            diffMin < 1440L -> "${diffMin / 60L}h ago"
            else -> String.format(Locale.US, "%dd ago", diffMin / 1440L)
        }
    }
}
