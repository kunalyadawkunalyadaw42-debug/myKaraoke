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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class LinkedSource(
    val id: String,
    val label: String,
    val loginUrl: String,
    val libraryUrl: String,
    val likedUrl: String,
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
        libraryUrl = "https://music.youtube.com/library/playlists",
        likedUrl = "https://music.youtube.com/playlist?list=LM",
        cookieDomain = "https://www.youtube.com",
        placeholder = "Playlist URL (list=...) or @handle / favorite artist",
        hint = "Sign in & tap \"Sync This Page\" on Library/Liked Music to pull ALL playlists & liked songs.",
        sourceFilter = MusicSourceFilter.YOUTUBE,
        authCookieKeys = listOf("SAPISID=", "__Secure-3PAPISID=", "__Secure-3PSID=", "SID=")
    ),
    SPOTIFY(
        id = "spotify",
        label = "Spotify",
        loginUrl = "https://open.spotify.com/",
        libraryUrl = "https://open.spotify.com/collection/playlists",
        likedUrl = "https://open.spotify.com/collection/tracks",
        cookieDomain = "https://open.spotify.com",
        placeholder = "Spotify playlist URL or favorite artist/mood",
        hint = "Sign in & open Library Playlists, then tap \"Sync This Page\" to import all playlists.",
        sourceFilter = MusicSourceFilter.SPOTIFY,
        authCookieKeys = listOf("sp_dc=")
    ),
    JIOSAAVN(
        id = "jiosaavn",
        label = "JioSaavn",
        loginUrl = "https://www.jiosaavn.com/",
        libraryUrl = "https://www.jiosaavn.com/my-music",
        likedUrl = "https://www.jiosaavn.com/my-music/songs",
        cookieDomain = "https://www.jiosaavn.com",
        placeholder = "JioSaavn playlist link or favorite singer/mood",
        hint = "Sign in & open My Music, then tap \"Sync This Page\" or paste a playlist link.",
        sourceFilter = MusicSourceFilter.JIOSAAVN,
        authCookieKeys = listOf("AT=", "L=", "jiosaavn_session")
    ),
    APPLE_MUSIC(
        id = "apple",
        label = "Apple Music",
        loginUrl = "https://music.apple.com/",
        libraryUrl = "https://music.apple.com/library/recently-added",
        likedUrl = "https://music.apple.com/library/songs",
        cookieDomain = "https://music.apple.com",
        placeholder = "Favorite artists, genres, or playlist name",
        hint = "Sign in to Apple Music & open Library, or enter your favorite artists.",
        sourceFilter = MusicSourceFilter.APPLE_MUSIC,
        authCookieKeys = listOf("media-user-token=", "mz_at0=", "itspod=")
    ),
    AUDIUS(
        id = "audius",
        label = "Audius",
        loginUrl = "https://audius.co/",
        libraryUrl = "https://audius.co/favorites",
        likedUrl = "https://audius.co/favorites",
        cookieDomain = "https://audius.co",
        placeholder = "Audius @handle or favorite artist/genre",
        hint = "Sign in & open Favorites, or enter your Audius @handle / genre.",
        sourceFilter = MusicSourceFilter.AUDIUS,
        authCookieKeys = listOf("audius", "session=", "auth_token")
    ),
    AMAZON(
        id = "amazon",
        label = "Amazon Music",
        loginUrl = "https://music.amazon.in/",
        libraryUrl = "https://music.amazon.in/my/playlists",
        likedUrl = "https://music.amazon.in/my/songs",
        cookieDomain = "https://music.amazon.in",
        placeholder = "Favorite artists, playlists, or mood keywords",
        hint = "Sign in & open My Playlists, or add your favorite artists.",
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
    val syncedPlaylistCount: Int = 0,
    val lastSyncedAtMs: Long = 0L,
    val learnedArtists: List<String> = emptyList(),
    val discoveredPlaylistUrls: List<String> = emptyList()
) {
    val isConnected: Boolean
        get() = isWebSignedIn || accountIdOrUrl.isNotBlank() || syncedTrackCount > 0 || discoveredPlaylistUrls.isNotEmpty()
}

data class AccountSyncResult(
    val source: LinkedSource,
    val tracks: List<MusicTrack>,
    val playlistsImported: Int,
    val learnedArtists: List<String>,
    val message: String
)

object AccountTasteManager {

    private const val PREFS = "mykaraoke_linked_accounts_v1"
    private const val KEY_SYNC_TO_FAVS = "sync_to_favorites"
    private const val KEY_STATE_PREFIX = "src_state_"
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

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

    fun markWebLoginUpdated(
        context: Context,
        source: LinkedSource,
        signedInHint: Boolean = false,
        capturedLinks: List<String> = emptyList()
    ) {
        ensureLoaded(context)
        val current = _accounts.value[source] ?: LinkedAccountState(source)
        val hasCookie = hasWebLoginCookie(source)
        val filteredPlaylists = capturedLinks
            .map { it.trim() }
            .filter {
                when (source) {
                    LinkedSource.SPOTIFY -> it.contains("/playlist/", true)
                    LinkedSource.YOUTUBE -> it.contains("list=", true)
                    else -> it.contains("playlist", true)
                }
            }
        val mergedPlaylists = (filteredPlaylists + current.discoveredPlaylistUrls).distinct().take(20)
        val updated = current.copy(
            isWebSignedIn = hasCookie || signedInHint || current.isWebSignedIn,
            discoveredPlaylistUrls = mergedPlaylists
        )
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

        _accounts.value.values.forEach { st ->
            st.learnedArtists.forEach { a ->
                val clean = a.trim()
                if (clean.length >= 2 &&
                    !clean.equals("Various Artists", true) &&
                    !clean.equals("Spotify Artist", true) &&
                    !clean.equals("YouTube Music", true) &&
                    !clean.equals("YouTube", true)
                ) {
                    counts[clean] = (counts[clean] ?: 0) + 4
                }
            }
            if (st.accountIdOrUrl.isNotBlank() && !st.accountIdOrUrl.startsWith("http", true) && !st.accountIdOrUrl.startsWith("@")) {
                st.accountIdOrUrl.split(",", ";").map { it.trim() }.filter { it.length >= 2 }.forEach { term ->
                    counts[term] = (counts[term] ?: 0) + 3
                }
            }
        }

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

    fun getSyncedPlaylistNames(): Set<String> {
        return LinkedSource.entries.map { "${it.label} •" }.toSet()
    }

    suspend fun syncSource(
        context: Context,
        source: LinkedSource,
        capturedLinks: List<String> = emptyList(),
        capturedTitles: List<String> = emptyList()
    ): AccountSyncResult = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        val state = _accounts.value[source] ?: LinkedAccountState(source)
        val input = state.accountIdOrUrl.trim()
        val cookieStr = if (source == LinkedSource.YOUTUBE) {
            CrossPlatformLikeSync.getYouTubeCookies()
        } else {
            runCatching { CookieManager.getInstance().getCookie(source.cookieDomain).orEmpty() }.getOrDefault("")
        }
        val isSignedIn = state.isWebSignedIn || source.hasAuthCookie(cookieStr)

        val discoveredPlaylists = (
            capturedLinks.filter {
                when (source) {
                    LinkedSource.SPOTIFY -> it.contains("/playlist/", true)
                    LinkedSource.YOUTUBE -> it.contains("list=", true)
                    else -> it.contains("playlist", true)
                }
            } + state.discoveredPlaylistUrls
        ).distinct().take(20)

        val importedPlaylists = mutableListOf<Pair<String, List<MusicTrack>>>()
        val allTracks = ArrayList<MusicTrack>()

        when (source) {
            LinkedSource.YOUTUBE -> {
                // 1. Direct video links captured from logged-in WebView DOM
                val domTracks = buildYouTubeDomTracks(capturedLinks, capturedTitles)
                if (domTracks.isNotEmpty()) {
                    importedPlaylists.add("YouTube • Page Sync" to domTracks)
                    allTracks.addAll(domTracks)
                }

                // 2. Explicit playlist URL in input
                extractYouTubePlaylistId(input)?.let { listId ->
                    val plTracks = fetchYouTubePlaylistTracks(listId, cookieStr)
                    if (plTracks.isNotEmpty()) {
                        importedPlaylists.add("YouTube • Playlist" to plTracks)
                        allTracks.addAll(plTracks)
                    }
                }

                // 3. Discovered playlist IDs from WebView Library (plus Liked Music LL/LM if signed in)
                val plIds = buildList {
                    discoveredPlaylists.forEach { url ->
                        extractYouTubePlaylistId(url)?.let { add(it) }
                    }
                    if (isSignedIn && cookieStr.isNotBlank()) {
                        add("LM")
                        add("LL")
                    }
                }.distinct().take(8)

                plIds.forEach { plId ->
                    val plTracks = fetchYouTubePlaylistTracks(plId, cookieStr)
                    if (plTracks.isNotEmpty()) {
                        val name = when (plId) {
                            "LM" -> "YouTube • Liked Music"
                            "LL" -> "YouTube • Liked Videos"
                            else -> "YouTube • List ${plId.take(6)}"
                        }
                        importedPlaylists.add(name to plTracks)
                        allTracks.addAll(plTracks)
                    }
                }

                // 4. InnerTube authenticated playlists/history browse when signed in
                if (isSignedIn && CrossPlatformLikeSync.hasSapisid(cookieStr)) {
                    val innerTracks = fetchYouTubeMusicBrowse(cookieStr, "FEmusic_liked_videos")
                        .ifEmpty { fetchYouTubeMusicBrowse(cookieStr, "FEmusic_history") }
                    if (innerTracks.isNotEmpty()) {
                        importedPlaylists.add("YouTube • Account History" to innerTracks)
                        allTracks.addAll(innerTracks)
                    }
                }

                // 5. Fallback keyword / handle search
                if (allTracks.isEmpty()) {
                    val query = extractQueryTerms(input)
                    if (query.isNotBlank()) {
                        val found = runCatching { YouTubeNewPipeSource.searchSongs(query, 24) }.getOrDefault(emptyList())
                        if (found.isNotEmpty()) {
                            importedPlaylists.add("YouTube • $query" to found)
                            allTracks.addAll(found)
                        }
                    }
                }
            }

            LinkedSource.SPOTIFY -> {
                // 1. Explicit playlist or track URL
                SpotifySource.extractSpotifyPlaylistId(input)?.let { plId ->
                    val (_, list) = SpotifySource.fetchPlaylistTracks(plId)
                    if (list.isNotEmpty()) {
                        val plTitle = list.firstOrNull()?.album?.ifBlank { "Playlist" } ?: "Playlist"
                        importedPlaylists.add("Spotify • $plTitle" to list)
                        allTracks.addAll(list)
                    }
                }
                SpotifySource.extractSpotifyTrackId(input)?.let { trId ->
                    SpotifySource.fetchTrackById(trId)?.let { allTracks.add(it) }
                }

                // 2. EVERY playlist link captured from signed-in Spotify WebView!
                val spIds = discoveredPlaylists
                    .mapNotNull { SpotifySource.extractSpotifyPlaylistId(it) }
                    .distinct()
                    .take(10)
                spIds.forEach { plId ->
                    val (_, list) = SpotifySource.fetchPlaylistTracks(plId)
                    if (list.isNotEmpty()) {
                        val plTitle = list.firstOrNull()?.album?.ifBlank { "Mix ${plId.take(5)}" } ?: "Mix ${plId.take(5)}"
                        importedPlaylists.add("Spotify • $plTitle" to list)
                        allTracks.addAll(list)
                    }
                }

                // 3. Direct track links captured from Spotify WebView (e.g. Liked Songs DOM!)
                capturedLinks.filter { it.contains("/track/", true) }.distinct().take(15).forEach { url ->
                    SpotifySource.extractSpotifyTrackId(url)?.let { trId ->
                        runCatching { SpotifySource.fetchTrackById(trId) }.getOrNull()?.let { allTracks.add(it) }
                    }
                }

                // 4. Fallback search from artist/mood input or captured DOM titles
                if (allTracks.isEmpty()) {
                    val query = extractQueryTerms(input)
                        .ifBlank { capturedTitles.firstOrNull().orEmpty() }
                    if (query.isNotBlank()) {
                        val found = MusicRepository.searchTracks(query, limit = 24, filter = MusicSourceFilter.SPOTIFY)
                        if (found.isNotEmpty()) {
                            importedPlaylists.add("Spotify • $query" to found)
                            allTracks.addAll(found)
                        }
                    }
                }
            }

            else -> {
                val queryCandidates = buildList {
                    val q = extractQueryTerms(input)
                    if (q.isNotBlank()) add(q)
                    capturedTitles.take(4).forEach { if (it.length in 3..60) add(it) }
                }.distinct().take(4)

                for (q in queryCandidates) {
                    val found = runCatching {
                        MusicRepository.searchTracks(q, limit = 16, filter = source.sourceFilter)
                    }.getOrDefault(emptyList())
                    if (found.isNotEmpty()) allTracks.addAll(found)
                }
                if (allTracks.isNotEmpty()) {
                    val label = if (queryCandidates.isNotEmpty()) queryCandidates.first().take(18) else "Taste"
                    importedPlaylists.add("${source.label} • $label" to allTracks.distinctBy { it.id })
                }
            }
        }

        val uniqueTracks = allTracks.distinctBy { it.id }.take(120)

        // Persist EACH synced playlist individually in Library!
        var playlistSavedCount = 0
        importedPlaylists.forEach { (plName, plTracks) ->
            val cleanTracks = plTracks.distinctBy { it.id }
            if (cleanTracks.isNotEmpty()) {
                val existing = MusicLibraryStore.getPlaylists(context).firstOrNull { it.name.equals(plName, true) }
                val pl = existing ?: MusicLibraryStore.createPlaylist(context, plName)
                cleanTracks.forEach { tr -> MusicLibraryStore.addTrackToPlaylist(context, pl.id, tr) }
                playlistSavedCount++
            }
        }
        // Also ensure a combined "<Source> • All Synced" list when tracks were added without a playlist
        if (uniqueTracks.isNotEmpty() && playlistSavedCount == 0) {
            val plName = "${source.label} • Synced"
            val existing = MusicLibraryStore.getPlaylists(context).firstOrNull { it.name.equals(plName, true) }
            val pl = existing ?: MusicLibraryStore.createPlaylist(context, plName)
            uniqueTracks.forEach { tr -> MusicLibraryStore.addTrackToPlaylist(context, pl.id, tr) }
            playlistSavedCount++
        }

        // Optional: also copy top synced likes to Favorites
        if (uniqueTracks.isNotEmpty() && _syncToFavorites.value) {
            val likedIds = MusicPlayerController.state.value.likedIds
            uniqueTracks.take(20).forEach { tr ->
                if (!likedIds.contains(tr.id)) {
                    runCatching { MusicPlayerController.toggleLike(context, tr) }
                }
            }
        }

        val learnedArtists = uniqueTracks
            .map { it.artist.substringBefore(",").substringBefore("•").trim() }
            .filter {
                it.length >= 2 &&
                    !it.equals("YouTube", true) &&
                    !it.equals("YouTube Music", true) &&
                    !it.equals("Spotify Artist", true) &&
                    !it.equals("Various Artists", true)
            }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(12)

        val updated = state.copy(
            isWebSignedIn = isSignedIn,
            syncedTrackCount = if (uniqueTracks.isNotEmpty()) uniqueTracks.size else state.syncedTrackCount,
            syncedPlaylistCount = (playlistSavedCount).coerceAtLeast(state.syncedPlaylistCount),
            lastSyncedAtMs = if (uniqueTracks.isNotEmpty()) System.currentTimeMillis() else state.lastSyncedAtMs,
            learnedArtists = if (learnedArtists.isNotEmpty()) learnedArtists else state.learnedArtists,
            discoveredPlaylistUrls = discoveredPlaylists
        )
        persistState(context, updated)

        val msg = when {
            uniqueTracks.isNotEmpty() ->
                "Synced ${uniqueTracks.size} songs (${playlistSavedCount} playlist) from ${source.label}!"
            isSignedIn ->
                "${source.label} connected! Open Library/Playlists in Web Login & tap \"Sync This Page\" (or paste a playlist link)."
            input.isBlank() ->
                "Sign in or paste a playlist link / favorite artist for ${source.label}."
            else ->
                "No songs found yet for ${source.label}. Check the link or tap Web Login."
        }
        AccountSyncResult(source, uniqueTracks, playlistSavedCount, learnedArtists, msg)
    }

    private fun buildYouTubeDomTracks(links: List<String>, titles: List<String>): List<MusicTrack> {
        val out = ArrayList<MusicTrack>()
        val seen = HashSet<String>()
        links.forEachIndexed { idx, link ->
            val vid = Regex("""(?:v=|youtu\.be/)([A-Za-z0-9_-]{6,15})""").find(link)?.groupValues?.getOrNull(1)
            if (vid != null && seen.add(vid)) {
                val rawTitle = titles.getOrNull(idx).orEmpty().trim()
                val title = if (rawTitle.length >= 2) rawTitle else "YouTube Track ($vid)"
                out.add(
                    MusicTrack(
                        id = "yt_$vid",
                        title = title,
                        artist = "YouTube Synced",
                        imageUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                        youtubeUrl = "https://www.youtube.com/watch?v=$vid",
                        sourceTag = "YT SYNC"
                    )
                )
            }
        }
        return out.take(40)
    }

    private fun fetchYouTubeMusicBrowse(cookieStr: String, browseId: String): List<MusicTrack> {
        return runCatching {
            val sapisid = CrossPlatformLikeSync.extractCookieValue(cookieStr, "__Secure-3PAPISID")
                .ifBlank { CrossPlatformLikeSync.extractCookieValue(cookieStr, "SAPISID") }
            if (sapisid.isBlank()) return@runCatching emptyList()

            val origin = "https://music.youtube.com"
            val authHeader = CrossPlatformLikeSync.computeSapisidHash(sapisid, origin)
            val bodyJson = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20250101.01.00")
                        put("hl", "en")
                    })
                })
                put("browseId", browseId)
            }.toString()

            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .header("User-Agent", DESKTOP_UA)
                .header("Origin", origin)
                .header("Referer", "$origin/")
                .header("Cookie", cookieStr)
                .header("Authorization", authHeader)
                .header("X-Origin", origin)
                .header("Content-Type", "application/json")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val raw = NetClient.httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string().orEmpty()
            }
            val out = ArrayList<MusicTrack>()
            collectMusicResponsiveRenderers(JSONObject(raw), out, maxItems = 40)
            out
        }.getOrDefault(emptyList())
    }

    private fun collectMusicResponsiveRenderers(node: Any?, out: MutableList<MusicTrack>, maxItems: Int) {
        if (node == null || out.size >= maxItems) return
        when (node) {
            is JSONObject -> {
                val m = node.optJSONObject("musicResponsiveListItemRenderer")
                if (m != null) {
                    val videoId = m.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
                    if (videoId.length >= 6) {
                        val cols = m.optJSONArray("flexColumns")
                        val title = readFlexColumn(cols, 0)
                        val artist = readFlexColumn(cols, 1).substringBefore("•").trim().ifBlank { "YouTube Music" }
                        if (title.isNotBlank()) {
                            out.add(
                                MusicTrack(
                                    id = "yt_$videoId",
                                    title = title,
                                    artist = artist,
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
                    collectMusicResponsiveRenderers(node.opt(keys.next()), out, maxItems)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= maxItems) break
                    collectMusicResponsiveRenderers(node.opt(i), out, maxItems)
                }
            }
        }
    }

    private fun readFlexColumn(cols: JSONArray?, index: Int): String {
        val textObj = cols?.optJSONObject(index)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
        return readText(textObj)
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
        if (input.matches(Regex("""^(PL|LL|LM|OLAK5uy_|RD)[A-Za-z0-9_-]{2,}$"""))) return input
        return null
    }

    private fun fetchYouTubePlaylistTracks(playlistId: String, cookieStr: String): List<MusicTrack> {
        return runCatching {
            val url = "https://www.youtube.com/playlist?list=$playlistId"
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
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
            collectPlaylistVideos(JSONObject(jsonStr), out, maxItems = 40)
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
            put("syncedPlCount", state.syncedPlaylistCount)
            put("lastSync", state.lastSyncedAtMs)
            put("artists", JSONArray(state.learnedArtists))
            put("plUrls", JSONArray(state.discoveredPlaylistUrls))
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
            val artistsArr = o.optJSONArray("artists")
            val artists = buildList {
                if (artistsArr != null) {
                    for (i in 0 until artistsArr.length()) {
                        val a = artistsArr.optString(i).trim()
                        if (a.isNotBlank()) add(a)
                    }
                }
            }
            val plArr = o.optJSONArray("plUrls")
            val plUrls = buildList {
                if (plArr != null) {
                    for (i in 0 until plArr.length()) {
                        val u = plArr.optString(i).trim()
                        if (u.isNotBlank()) add(u)
                    }
                }
            }
            LinkedAccountState(
                source = source,
                accountIdOrUrl = o.optString("input"),
                isWebSignedIn = o.optBoolean("webSignedIn", false),
                syncedTrackCount = o.optInt("syncedCount", 0),
                syncedPlaylistCount = o.optInt("syncedPlCount", 0),
                lastSyncedAtMs = o.optLong("lastSync", 0L),
                learnedArtists = artists,
                discoveredPlaylistUrls = plUrls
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
