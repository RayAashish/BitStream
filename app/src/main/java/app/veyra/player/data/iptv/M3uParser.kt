package app.veyra.player.data.iptv

import app.veyra.player.data.db.ChannelEntity

/**
 * Fast, allocation-light M3U / M3U8 playlist parser supporting #EXTINF metadata,
 * tvg-logo, group-title (with quoted commas), CRLF/LF endings, and inline comments.
 */
object M3uParser {
    private val ATTR_REGEX = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    fun parse(
        content: String,
        defaultCategory: String,
        sourceId: String,
        maxChannels: Int = 400,
    ): List<ChannelEntity> {
        val result = ArrayList<ChannelEntity>(minOf(maxChannels, 128))
        val lines = content.lineSequence()
        var pendingName = ""
        var pendingLogo = ""
        var pendingGroup = ""

        for (rawLine in lines) {
            if (result.size >= maxChannels) break
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val attrs = mutableMapOf<String, String>()
                    ATTR_REGEX.findAll(line).forEach { match ->
                        attrs[match.groupValues[1].lowercase()] = match.groupValues[2].trim()
                    }
                    pendingLogo = attrs["tvg-logo"].orEmpty()
                    pendingGroup = attrs["group-title"].orEmpty()
                    // Title appears after the last unquoted comma
                    pendingName = extractDisplayName(line)
                }
                line.startsWith("#") -> {
                    // Ignore #EXTM3U, #EXTVLCOPT, #EXTGRP, etc.
                }
                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) ||
                    line.startsWith("rtsp://", ignoreCase = true) -> {
                    val name = pendingName.ifBlank { line.substringAfterLast('/').substringBefore('?').ifBlank { "Live Channel" } }
                    val category = normalizeCategory(pendingGroup, defaultCategory)
                    result.add(
                        ChannelEntity(
                            url = line,
                            name = name,
                            logoUrl = pendingLogo,
                            groupTitle = pendingGroup.ifBlank { defaultCategory },
                            category = category,
                            sourceId = sourceId,
                            fetchedAt = System.currentTimeMillis(),
                        )
                    )
                    pendingName = ""
                    pendingLogo = ""
                    pendingGroup = ""
                }
            }
        }
        return result
    }

    private fun extractDisplayName(extInfLine: String): String {
        var inQuotes = false
        var lastComma = -1
        for (i in extInfLine.indices) {
            when (extInfLine[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) lastComma = i
            }
        }
        return if (lastComma >= 0 && lastComma + 1 < extInfLine.length) {
            extInfLine.substring(lastComma + 1).trim()
        } else {
            ""
        }
    }

    private fun normalizeCategory(groupTitle: String, fallback: String): String {
        val g = groupTitle.lowercase()
        return when {
            fallback == "Custom" -> "Custom"
            g.contains("sport") -> "Sports"
            g.contains("news") -> "News"
            g.contains("movie") || g.contains("cinema") || g.contains("film") -> "Movies"
            g.contains("music") -> "Music"
            g.contains("entertain") || g.contains("general") || g.contains("comedy") -> "Entertainment"
            else -> fallback
        }
    }
}
