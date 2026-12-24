package com.ahadu.player.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue

/**
 * Visibility state for the player chrome (transport controls and lock mode).
 * Snapshot state kept outside the composable so lock/unlock behavior is
 * deterministic and unit-testable.
 */
class PlayerChromeState(
    initialLocked: Boolean = false,
    initialControlsVisible: Boolean = true,
    initialInteraction: Int = 0,
) {
    var locked by mutableStateOf(initialLocked)
        private set
    var controlsVisible by mutableStateOf(initialControlsVisible && !initialLocked)
        private set
    var interaction by mutableIntStateOf(initialInteraction)
        private set

    /** Any interaction reveals the controls again unless the player is locked. */
    fun interact() {
        if (locked) return
        controlsVisible = true
        interaction++
    }

    /** Single tap toggles the controls, like other players. */
    fun toggle() {
        if (locked) return
        controlsVisible = !controlsVisible
        interaction++
    }

    /** Locking always hides the controls so only the unlock affordance remains. */
    fun lock() {
        locked = true
        controlsVisible = false
        interaction++
    }

    /** Unlocking immediately brings the controls back and restarts auto-hide. */
    fun unlock() {
        locked = false
        controlsVisible = true
        interaction++
    }

    /** Called by the auto-hide timer; never hides the chrome while locked. */
    fun hideControls() {
        if (!locked) controlsVisible = false
    }

    companion object {
        val Saver = listSaver<PlayerChromeState, Any>(
            save = { listOf(it.locked, it.controlsVisible, it.interaction) },
            restore = {
                PlayerChromeState(
                    initialLocked = it[0] as Boolean,
                    initialControlsVisible = it[1] as Boolean,
                    initialInteraction = it[2] as Int,
                )
            },
        )
    }
}
