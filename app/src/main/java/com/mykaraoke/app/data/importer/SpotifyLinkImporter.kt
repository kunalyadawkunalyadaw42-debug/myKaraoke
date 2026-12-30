package com.mykaraoke.app.data.importer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ImportedSpotifyTrack(
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
    val spotifyUrl: String
)

data class SpotifyImportResult(
    val isPlaylist: Boolean,
    val playlistName: String?,
    val sourceUrl: String,
    val tracks: List<ImportedSpotifyTrack>
)

class SpotifyLinkImporter(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {

    suspend fun importFromLink(rawInput: String): Result<SpotifyImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = normalizeSpotifyUrl(rawInput.trim())
                ?: throw IllegalArgumentException("Please paste a valid Spotify track or playlist link.")

            val resolvedUrl = if (normalizedUrl.contains("spotify.link")) {
                resolveRedirect(normalizedUrl)
            } else {
                normalizedUrl
            }

            val trackMatch = TRACK_URL_REGEX.find(resolvedUrl)
            val playlistMatch = PLAYLIST_URL_REGEX.find(resolvedUrl)

            when {
                playlistMatch != null -> {
                    val playlistId = playlistMatch.groupValues[1]
                    fetchPlaylistMetadata(playlistId, resolvedUrl)
                }
                trackMatch != null -> {
                    val trackId = trackMatch.groupValues[1]
                    fetchTrackMetadata(trackId, resolvedUrl)
                }
                else -> {
                    throw IllegalArgumentException("Unsupported Spotify URL. Use a track or playlist link.")
                }
            }
        }
    }

    private fun normalizeSpotifyUrl(input: String): String? {
        if (input.startsWith("spotify:track:")) {
            val id = input.removePrefix("spotify:track:").substringBefore('?')
            return "https://open.spotify.com/track/$id"
        }
        if (input.startsWith("spotify:playlist:")) {
            val id = input.removePrefix("spotify:playlist:").substringBefore('?')
            return "https://open.spotify.com/playlist/$id"
        }
        val urlRegex = Regex("https?://[^\\s]+")
        val found = urlRegex.find(input)?.value ?: return null
        return if (found.contains("spotify.com") || found.contains("spotify.link")) found else null
    }

    private fun resolveRedirect(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_USER_AGENT)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            return response.request.url.toString()
        }
    }

    private fun fetchTrackMetadata(trackId: String, originalUrl: String): SpotifyImportResult {
        // 1. Try Spotify embed __NEXT_DATA__ JSON (contains clean title + artist + duration)
        val embedHtml = fetchUrl("https://open.spotify.com/embed/track/$trackId")
        val nextData = extractNextDataJson(embedHtml)
        if (nextData != null) {
            val entity = nextData.optJSONObject("props")
                ?.optJSONObject("pageProps")
                ?.optJSONObject("state")
                ?.optJSONObject("data")
                ?.optJSONObject("entity")
            if (entity != null) {
                val title = entity.optString("name").ifBlank { entity.optString("title") }.trim()
                val artistsArray = entity.optJSONArray("artists")
                val artist = buildString {
                    if (artistsArray != null) {
                        for (i in 0 until artistsArray.length()) {
                            val name = artistsArray.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                            if (name.isNotEmpty()) {
                                if (isNotEmpty()) append(", ")
                                append(name)
                            }
                        }
                    }
                }.ifBlank { entity.optString("subtitle").trim() }
                val durationMs = entity.optLong("duration", 0L)
                if (title.isNotBlank()) {
                    return SpotifyImportResult(
                        isPlaylist = false,
                        playlistName = null,
                        sourceUrl = originalUrl,
                        tracks = listOf(
                            ImportedSpotifyTrack(
                                title = title,
                                artist = artist.ifBlank { "Unknown Artist" },
                                durationMs = durationMs,
                                spotifyUrl = originalUrl
                            )
                        )
                    )
                }
            }
        }

        // 2. Fallback: public OpenGraph tags on open.spotify.com/track/<id>
        val pageHtml = fetchUrl("https://open.spotify.com/track/$trackId")
        val ogTitle = extractMetaContent(pageHtml, "og:title")
        val ogDesc = extractMetaContent(pageHtml, "og:description")
        val musician = extractMetaContent(pageHtml, "music:musician_description")

        if (!ogTitle.isNullOrBlank()) {
            val artist = musician?.takeIf { it.isNotBlank() }
                ?: ogDesc?.substringBefore("·")?.trim().orEmpty()
            return SpotifyImportResult(
                isPlaylist = false,
                playlistName = null,
                sourceUrl = originalUrl,
                tracks = listOf(
                    ImportedSpotifyTrack(
                        title = ogTitle.trim(),
                        artist = artist.ifBlank { "Unknown Artist" },
                        spotifyUrl = originalUrl
                    )
                )
            )
        }

        // 3. Final fallback: oEmbed endpoint
        val oembedRaw = fetchUrl("https://open.spotify.com/oembed?url=${URLEncoder.encode(originalUrl, "UTF-8")}")
        if (oembedRaw.isNotBlank()) {
            val oembed = JSONObject(oembedRaw)
            val title = oembed.optString("title").trim()
            if (title.isNotBlank()) {
                return SpotifyImportResult(
                    isPlaylist = false,
                    playlistName = null,
                    sourceUrl = originalUrl,
                    tracks = listOf(
                        ImportedSpotifyTrack(
                            title = title,
                            artist = oembed.optString("author_name", "Unknown Artist").ifBlank { "Unknown Artist" },
                            spotifyUrl = originalUrl
                        )
                    )
                )
            }
        }

        throw IllegalStateException("Could not extract track metadata from Spotify link.")
    }

    private fun fetchPlaylistMetadata(playlistId: String, originalUrl: String): SpotifyImportResult {
        val embedHtml = fetchUrl("https://open.spotify.com/embed/playlist/$playlistId")
        val nextData = extractNextDataJson(embedHtml)
        val tracks = mutableListOf<ImportedSpotifyTrack>()
        var playlistName: String? = null

        if (nextData != null) {
            val entity = nextData.optJSONObject("props")
                ?.optJSONObject("pageProps")
                ?.optJSONObject("state")
                ?.optJSONObject("data")
                ?.optJSONObject("entity")
            if (entity != null) {
                playlistName = entity.optString("name").ifBlank { entity.optString("title") }.trim()
                    .ifBlank { null }
                val trackList = entity.optJSONArray("trackList")
                if (trackList != null) {
                    for (i in 0 until trackList.length()) {
                        val item = trackList.optJSONObject(i) ?: continue
                        val title = item.optString("title").ifBlank { item.optString("name") }.trim()
                        val artist = item.optString("subtitle").trim().ifBlank { "Unknown Artist" }
                        val durationMs = item.optLong("duration", 0L)
                        val trackUri = item.optString("uri")
                        val trackUrl = if (trackUri.startsWith("spotify:track:")) {
                            "https://open.spotify.com/track/${trackUri.removePrefix("spotify:track:")}"
                        } else {
                            originalUrl
                        }
                        if (title.isNotBlank()) {
                            tracks.add(
                                ImportedSpotifyTrack(
                                    title = title,
                                    artist = artist,
                                    durationMs = durationMs,
                                    spotifyUrl = trackUrl
                                )
                            )
                        }
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            // Fallback to oEmbed for playlist name at least
            val oembedRaw = fetchUrl("https://open.spotify.com/oembed?url=${URLEncoder.encode(originalUrl, "UTF-8")}")
            if (oembedRaw.isNotBlank()) {
                val oembed = JSONObject(oembedRaw)
                val title = oembed.optString("title").trim()
                if (title.isNotBlank()) {
                    playlistName = title
                }
            }
        }

        if (tracks.isEmpty()) {
            throw IllegalStateException("No tracks found in Spotify playlist. Make sure the playlist is public.")
        }

        return SpotifyImportResult(
            isPlaylist = true,
            playlistName = playlistName ?: "Spotify Playlist",
            sourceUrl = originalUrl,
            tracks = tracks
        )
    }

    private fun fetchUrl(url: String): String {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_USER_AGENT)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string().orEmpty() else ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractNextDataJson(html: String): JSONObject? {
        if (html.isBlank()) return null
        val match = NEXT_DATA_REGEX.find(html) ?: return null
        return try {
            JSONObject(match.groupValues[1])
        } catch (_: Exception) {
            null
        }
    }

    private fun extractMetaContent(html: String, propertyOrName: String): String? {
        if (html.isBlank()) return null
        val pattern1 = Regex(
            """<meta[^>]+(?:property|name)=["']${Regex.escape(propertyOrName)}["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val pattern2 = Regex(
            """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']${Regex.escape(propertyOrName)}["']""",
            RegexOption.IGNORE_CASE
        )
        val raw = pattern1.find(html)?.groupValues?.getOrNull(1)
            ?: pattern2.find(html)?.groupValues?.getOrNull(1)
            ?: return null
        return decodeHtmlEntities(raw)
    }

    private fun decodeHtmlEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&#x27;", "'")
        .replace("&#39;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    companion object {
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        private val TRACK_URL_REGEX = Regex("open\\.spotify\\.com/(?:intl-[a-z-]+/)?track/([A-Za-z0-9]+)")
        private val PLAYLIST_URL_REGEX = Regex("open\\.spotify\\.com/(?:intl-[a-z-]+/)?playlist/([A-Za-z0-9]+)")
        private val NEXT_DATA_REGEX = Regex(
            """<script\s+id="__NEXT_DATA__"[^>]*>(.*?)</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
    }
}
