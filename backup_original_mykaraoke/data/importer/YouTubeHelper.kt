package com.mykaraoke.app.data.importer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class YouTubeSearchItem(
    val videoId: String,
    val title: String,
    val channel: String,
    val durationText: String
)

object YouTubeHelper {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val videoIdPatterns = listOf(
        Regex("(?:youtube\\.com/watch\\?(?:.*&)?v=|youtu\\.be/|youtube\\.com/embed/|youtube\\.com/shorts/)([A-Za-z0-9_-]{11})"),
        Regex("^([A-Za-z0-9_-]{11})$")
    )

    fun extractVideoId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null
        for (pattern in videoIdPatterns) {
            val match = pattern.find(trimmed)
            if (match != null) {
                return match.groupValues[1]
            }
        }
        return null
    }

    /**
     * Searches public YouTube search results via OkHttp (no API key required)
     * appending "karaoke instrumental" when [appendKaraoke] is true.
     */
    suspend fun searchKaraokeVideos(
        query: String,
        appendKaraoke: Boolean = true
    ): Result<List<YouTubeSearchItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return@runCatching emptyList()

            val fullQuery = if (appendKaraoke && !trimmed.contains("karaoke", ignoreCase = true)) {
                "$trimmed karaoke instrumental"
            } else {
                trimmed
            }

            val encoded = URLEncoder.encode(fullQuery, "UTF-8")
            val request = Request.Builder()
                .url("https://www.youtube.com/results?search_query=$encoded")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                )
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()

            val html = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Search request failed (${response.code})")
                }
                response.body?.string().orEmpty()
            }

            val jsonMarker = "var ytInitialData = "
            val startIdx = html.indexOf(jsonMarker)
            if (startIdx < 0) return@runCatching emptyList()
            val afterMarker = html.substring(startIdx + jsonMarker.length)
            val endIdx = afterMarker.indexOf(";</script>")
            if (endIdx <= 0) return@runCatching emptyList()

            val root = JSONObject(afterMarker.substring(0, endIdx))
            val items = mutableListOf<YouTubeSearchItem>()
            collectVideoRenderers(root, items)
            items.distinctBy { it.videoId }.take(15)
        }
    }

    private fun collectVideoRenderers(node: Any?, out: MutableList<YouTubeSearchItem>) {
        if (out.size >= 20) return
        when (node) {
            is JSONObject -> {
                if (node.has("videoRenderer")) {
                    val vr = node.optJSONObject("videoRenderer")
                    if (vr != null) {
                        val id = vr.optString("videoId")
                        val title = readRunsOrSimpleText(vr.optJSONObject("title"))
                        val channel = readRunsOrSimpleText(vr.optJSONObject("ownerText"))
                        val length = readRunsOrSimpleText(vr.optJSONObject("lengthText"))
                        if (id.length == 11 && title.isNotBlank()) {
                            out.add(
                                YouTubeSearchItem(
                                    videoId = id,
                                    title = title,
                                    channel = channel.ifBlank { "YouTube" },
                                    durationText = length
                                )
                            )
                        }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    collectVideoRenderers(node.opt(key), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectVideoRenderers(node.opt(i), out)
                }
            }
        }
    }

    private fun readRunsOrSimpleText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }.trim()
    }
}
