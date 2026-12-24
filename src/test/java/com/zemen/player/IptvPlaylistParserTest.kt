package com.zemen.player

import com.zemen.player.data.IptvPlaylistParser
import com.zemen.player.data.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IptvPlaylistParserTest {
    @Test
    fun `parses channel details and resolves relative stream urls`() {
        val channels = IptvPlaylistParser.parse(
            """
                #EXTM3U
                #EXTINF:-1 tvg-name="News HD" tvg-logo="logos/news.png" group-title="News",ignored title
                streams/news.m3u8
            """.trimIndent(),
            "https://tv.example/lists/home.m3u",
            "home.m3u",
        )

        assertEquals(1, channels.size)
        assertEquals("News HD", channels.single().title)
        assertEquals("IPTV · News", channels.single().folder)
        assertEquals("https://tv.example/lists/streams/news.m3u8", channels.single().uri)
        assertEquals("https://tv.example/lists/logos/news.png", channels.single().artworkUri)
        assertEquals("application/vnd.apple.mpegurl", channels.single().mimeType)
        assertEquals(MediaKind.Video, channels.single().kind)
        assertTrue(channels.single().isLive)
    }

    @Test
    fun `rejects invalid playlists and unsupported stream schemes`() {
        try {
            IptvPlaylistParser.parse("#EXTM3U\n#EXTINF:-1,Radio\nfile:///private", "content://list", "list")
            throw AssertionError("Expected playlist with no web channels to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertEquals("No playable HTTP or HTTPS channels were found.", expected.message)
        }
    }
}
