package com.mykaraoke.app.data.lyrics

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val offsetMs: Long = 0L
)

object LrcParser {

    private val timestampRegex = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
    private val offsetRegex = Regex("^\\[offset:\\s*([+-]?\\d+)\\s*\\]$", RegexOption.IGNORE_CASE)
    private val metadataTagRegex = Regex("^\\[[a-zA-Z]+:.*\\]$")

    fun parse(rawContent: String): ParsedLyrics {
        if (rawContent.isBlank()) {
            return ParsedLyrics(emptyList(), isSynced = false)
        }

        val timedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<String>()
        var parsedOffsetMs = 0L

        for (rawLine in rawContent.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val offsetMatch = offsetRegex.matchEntire(trimmed)
            if (offsetMatch != null) {
                parsedOffsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }

            val matches = timestampRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val text = timestampRegex.replace(trimmed, "").trim()
                if (text.isNotEmpty()) {
                    for (match in matches) {
                        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracRaw = match.groupValues[3]
                        val millis = when (fracRaw.length) {
                            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                            3 -> fracRaw.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        val timeMs = minutes * 60_000L + seconds * 1_000L + millis
                        timedLines.add(LyricLine(timeMs = timeMs, text = text))
                    }
                }
            } else if (!metadataTagRegex.matches(trimmed)) {
                plainLines.add(trimmed)
            }
        }

        if (timedLines.isNotEmpty()) {
            return ParsedLyrics(
                lines = timedLines.sortedBy { it.timeMs },
                isSynced = true,
                offsetMs = parsedOffsetMs
            )
        }

        val fallbackLines = plainLines.mapIndexed { index, line ->
            LyricLine(timeMs = index * 3500L, text = line)
        }
        return ParsedLyrics(lines = fallbackLines, isSynced = false)
    }

    /**
     * Binary search for the active lyric line index at [positionMs].
     * Returns -1 if playback is before the first timestamped line.
     */
    fun findActiveLineIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        offsetMs: Long = 0L
    ): Int {
        if (lines.isEmpty()) return -1
        val effectivePos = positionMs + offsetMs
        if (effectivePos < lines.first().timeMs) return -1

        var low = 0
        var high = lines.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= effectivePos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
