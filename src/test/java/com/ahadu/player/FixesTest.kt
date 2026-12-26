package com.ahadu.player

import com.ahadu.player.data.LocalNetwork
import com.ahadu.player.data.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FixesTest {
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
