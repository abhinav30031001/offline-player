package com.maabhajan.app.data.network

import java.util.regex.Pattern

/**
 * Extracts one or more clean 11-character YouTube video IDs from shared text/links
 * (youtube.com/watch?v=..., youtu.be/..., music.youtube.com/watch?v=..., shorts/...).
 */
object YouTubeLinkParser {
    private val ID_PATTERN = Pattern.compile(
        "(?:v=|/v/|youtu\\.be/|/shorts/|/live/)([A-Za-z0-9_-]{11})(?:[^A-Za-z0-9_-]|$)"
    )
    private val RAW_ID_PATTERN = Pattern.compile("^([A-Za-z0-9_-]{11})$")

    fun extractVideoId(input: String?): String? = extractAllVideoIds(input).firstOrNull()

    fun extractAllVideoIds(input: String?): List<String> {
        if (input.isNullOrBlank()) return emptyList()
        val found = LinkedHashSet<String>()
        val matcher = ID_PATTERN.matcher(input)
        while (matcher.find()) {
            matcher.group(1)?.let { found.add(it) }
        }
        if (found.isEmpty()) {
            val trimmed = input.trim()
            val rawMatcher = RAW_ID_PATTERN.matcher(trimmed)
            if (rawMatcher.matches()) {
                rawMatcher.group(1)?.let { found.add(it) }
            }
        }
        return found.toList()
    }
}
