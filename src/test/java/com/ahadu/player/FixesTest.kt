package com.ahadu.player

import com.ahadu.player.data.IptvPlaylistParser
import com.ahadu.player.data.LocalNetwork
import com.ahadu.player.data.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FixesTest {
    private fun parse(body: String) =
        IptvPlaylistParser.parse("#EXTM3U\n$body", "https://tv.example/a.m3u", "a.m3u")

    @Test
    fun `channel ids follow the stream address`() {
        val a = "#EXTINF:-1,A\nhttps://s.example/a\n"
        val b = "#EXTINF:-1,B\nhttps://s.example/b\n"
        assertEquals(parse(a + b).map { it.id }, parse(b + a).map { it.id }.reversed())
        assertEquals(2, parse(a + a).map { it.id }.toSet().size)
    }

    @Test
    fun `long playlists keep the first channels`() {
        val body = (1..1_005).joinToString("\n") { "#EXTINF:-1,C$it\nhttps://s.example/$it" }
        assertEquals(IptvPlaylistParser.MAX_CHANNELS, parse(body).size)
    }

    @Test
    fun `pin hashes are salted and verifiable`() {
        val first = PinHasher.hash("1234")
        assertTrue(PinHasher.verify("1234", first))
        assertFalse(PinHasher.verify("4321", first))
        assertFalse(PinHasher.verify("", first))
        assertFalse(PinHasher.verify("1234", "v2:not-hex:not-hex"))
        assertFalse(first == PinHasher.hash("1234"))
    }

    @Test
    fun `recognises local addresses`() {
        assertTrue(LocalNetwork.isLocal("http://192.168.1.5/list.m3u"))
        assertFalse(LocalNetwork.isLocal("https://tv.example/list.m3u"))
    }
}
