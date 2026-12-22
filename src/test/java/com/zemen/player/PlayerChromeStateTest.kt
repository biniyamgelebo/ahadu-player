package com.zemen.player

import com.zemen.player.ui.player.PlayerChromeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerChromeStateTest {

    @Test
    fun lockHidesControlsAndBlocksInteractions() {
        val chrome = PlayerChromeState()
        assertTrue(chrome.controlsVisible)

        chrome.lock()

        assertTrue(chrome.locked)
        assertFalse(chrome.controlsVisible)

        val interactionsAfterLock = chrome.interaction
        chrome.interact()
        assertFalse(chrome.controlsVisible)
        assertEquals(interactionsAfterLock, chrome.interaction)
    }

    @Test
    fun unlockRestoresControlsAndRestartsAutoHide() {
        val chrome = PlayerChromeState()
        chrome.lock()
        val beforeUnlock = chrome.interaction

        chrome.unlock()

        assertFalse(chrome.locked)
        assertTrue(chrome.controlsVisible)
        assertTrue(chrome.interaction > beforeUnlock)
    }

    @Test
    fun hideControlsIsIgnoredWhileLocked() {
        val chrome = PlayerChromeState()
        chrome.lock()
        chrome.hideControls()
        chrome.unlock()
        // unlock must always leave controls visible, even if hide was requested
        assertTrue(chrome.controlsVisible)
    }

    @Test
    fun savedLockedStateRestoresWithoutVisibleControls() {
        val saved = listOf(true, true, 4)
        val restored = PlayerChromeState(
            initialLocked = saved[0] as Boolean,
            initialControlsVisible = saved[1] as Boolean,
            initialInteraction = saved[2] as Int,
        )
        assertTrue(restored.locked)
        assertFalse(restored.controlsVisible)
        assertEquals(4, restored.interaction)
    }

    @Test
    fun tapTogglesControlsWhileUnlocked() {
        val chrome = PlayerChromeState()
        assertTrue(chrome.controlsVisible)

        chrome.toggle()
        assertFalse(chrome.controlsVisible)

        chrome.toggle()
        assertTrue(chrome.controlsVisible)
    }
}
