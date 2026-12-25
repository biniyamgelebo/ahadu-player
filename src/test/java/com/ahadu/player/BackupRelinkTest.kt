package com.ahadu.player

import com.ahadu.player.data.BackupPayload
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.data.relinkBackup
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupRelinkTest {
    private fun track(id: Int) = MediaTrack(
        id = "content://media/$id",
        uri = "content://media/$id",
        title = "song",
        restoreDisplayName = "song.mp3",
    )

    @Test
    fun `device files are matched by name on a new phone`() {
        val backup = BackupPayload(
            playlists = mapOf("mix" to listOf(track(1))),
            favoriteIds = setOf(track(1).id),
        )
        val restored = relinkBackup(backup, listOf(track(9)))
        assertEquals(track(9).id, restored.playlists.getValue("mix").single().id)
        assertEquals(setOf(track(9).id), restored.favoriteIds)
    }
}
