package com.maabhajan.app.data.network

import java.util.regex.Pattern

/**
 * Extracts a clean 11-character YouTube video ID from shared links
 * (youtube.com/watch?v=..., youtu.be/..., music.youtube.com/watch?v=..., shorts/...).
 */
object YouTubeLinkParser {
    private val ID_PATTERNS = listOf(
        Pattern.compile("(?:v=|/v/|youtu\\.be/|/shorts/|/live/)([A-Za-z0-9_-]{11})(?:[^A-Za-z0-9_-]|$)"),
        Pattern.compile("^([A-Za-z0-9_-]{11})$")
    )

    fun extractVideoId(input: String?): String? {
        if (input.isNullOrBlank()) return null
        val trimmed = input.trim()
        for (pattern in ID_PATTERNS) {
            val matcher = pattern.matcher(trimmed)
            if (matcher.find()) {
                return matcher.group(1)
            }
        }
        return null
    }
}
