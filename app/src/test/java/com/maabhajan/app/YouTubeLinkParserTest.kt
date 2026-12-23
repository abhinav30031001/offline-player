package com.maabhajan.app

import com.maabhajan.app.data.network.YouTubeLinkParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeLinkParserTest {

    @Test
    fun extractsVideoIdFromCommonFormats() {
        assertEquals("dQw4w9WgXcQ", YouTubeLinkParser.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeLinkParser.extractVideoId("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals("dQw4w9WgXcQ", YouTubeLinkParser.extractVideoId("https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RD"))
        assertEquals("dQw4w9WgXcQ", YouTubeLinkParser.extractVideoId("https://youtube.com/shorts/dQw4w9WgXcQ"))
        assertNull(YouTubeLinkParser.extractVideoId("hello world"))
    }
}
