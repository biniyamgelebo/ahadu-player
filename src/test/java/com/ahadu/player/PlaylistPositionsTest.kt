package com.ahadu.player

import com.ahadu.player.data.fullPlaylistIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistPositionsTest {
    private val ids = listOf("a", "secret", "b")

    @Test
    fun `hidden items are skipped`() {
        assertEquals(0, fullPlaylistIndex(ids, setOf("secret"), 0))
        assertEquals(2, fullPlaylistIndex(ids, setOf("secret"), 1))
    }

    @Test
    fun `rows outside the list are rejected`() {
        assertEquals(-1, fullPlaylistIndex(ids, setOf("secret"), 2))
        assertEquals(-1, fullPlaylistIndex(ids, emptySet(), -1))
    }
}
