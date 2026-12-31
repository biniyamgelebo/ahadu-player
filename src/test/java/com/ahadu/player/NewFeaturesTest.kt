package com.ahadu.player

import com.ahadu.player.data.BackupCodec
import com.ahadu.player.data.BackupPayload
import com.ahadu.player.data.LrcParser
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewFeaturesTest {

    @Test
    fun parsesSyncedLrcWithOffsetAndMultiTimestamps() {
        val raw = """
            [ar:Test Artist]
            [ti:Test Song]
            [offset:500]
            [00:01.00]First line
            [00:05.50][00:10.00]Chorus
        """.trimIndent()
        val parsed = LrcParser.parse(raw, source = "test.lrc")
        assertNotNull(parsed)
        assertTrue(parsed!!.synced)
        assertEquals("test.lrc", parsed.source)
        assertEquals(3, parsed.lines.size)
        // Positive offset shifts timestamps earlier by 500ms
        assertEquals(500L, parsed.lines[0].timeMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(5_000L, parsed.lines[1].timeMs)
        assertEquals("Chorus", parsed.lines[1].text)
        assertEquals(9_500L, parsed.lines[2].timeMs)
        assertEquals("Chorus", parsed.lines[2].text)

        assertEquals(-1, LrcParser.activeLineIndex(parsed.lines, 100L))
        assertEquals(0, LrcParser.activeLineIndex(parsed.lines, 500L))
        assertEquals(0, LrcParser.activeLineIndex(parsed.lines, 4_999L))
        assertEquals(1, LrcParser.activeLineIndex(parsed.lines, 6_000L))
        assertEquals(2, LrcParser.activeLineIndex(parsed.lines, 12_000L))
    }

    @Test
    fun parsesPlainTextLyricsAsUnsynced() {
        val raw = "\uFEFFLine one\r\nLine two\r\n"
        val parsed = LrcParser.parse(raw)
        assertNotNull(parsed)
        assertFalse(parsed!!.synced)
        assertEquals(listOf("Line one", "Line two"), parsed.lines.map { it.text })
        assertEquals(-1, LrcParser.activeLineIndex(parsed.lines, 5_000L))
    }

    @Test
    fun returnsNullForBlankLyrics() {
        assertNull(LrcParser.parse("   \n\t  "))
        assertNull(LrcParser.parse("[ar:Only Metadata]"))
    }

    @Test
    fun backupRoundTripPreservesPlaylistsAndFavorites() {
        val trackA = MediaTrack(
            id = "track-1",
            uri = "content://media/external/audio/media/1",
            title = "Song A",
            artist = "Artist A",
            kind = MediaKind.Audio,
            durationMs = 180_000L,
        )
        val trackB = MediaTrack(
            id = "track-2",
            uri = "https://example.com/video.mp4",
            title = "Video B",
            kind = MediaKind.Video,
        )
        val original = BackupPayload(
            version = BackupPayload.CURRENT_VERSION,
            exportedAtMs = 1_700_000_000_000L,
            playlists = mapOf(
                "Favorites Mix" to listOf(trackA, trackB),
                "Road Trip" to listOf(trackA),
            ),
            favoriteIds = setOf("track-1", "track-2"),
        )
        val encoded = BackupCodec.encode(original)
        val decoded = BackupCodec.decode(encoded).getOrThrow()

        assertEquals(original.favoriteIds, decoded.favoriteIds)
        assertEquals(original.playlists.keys, decoded.playlists.keys)
        assertEquals(2, decoded.playlists["Favorites Mix"]?.size)
        assertEquals("Song A", decoded.playlists["Favorites Mix"]?.first()?.title)
        assertEquals(180_000L, decoded.playlists["Favorites Mix"]?.first()?.durationMs)
    }

    @Test
    fun backupRejectsWrongFormatAndEmptyInput() {
        assertTrue(BackupCodec.decode("").isFailure)
        assertTrue(BackupCodec.decode("""{"format":"other-app","version":1}""").isFailure)
        assertTrue(BackupCodec.decode("""{"unrelated":true}""").isFailure)
    }

    @Test
    fun backupRequiresSupportedVersion() {
        assertTrue(BackupCodec.decode("""{"format":"ahadu-backup"}""").isFailure)
        assertTrue(BackupCodec.decode("""{"format":"ahadu-backup","version":"1"}""").isFailure)
        assertTrue(BackupCodec.decode("""{"format":"ahadu-backup","version":0}""").isFailure)
        assertTrue(
            BackupCodec.decode("""{"format":"ahadu-backup","version":99}""").isFailure
        )
    }

    @Test
    fun backupDropsNegativeResumePositions() {
        val decoded = BackupCodec.decode(
            """{"format":"ahadu-backup","version":1,"positions":{"a":-5,"b":120}}"""
        ).getOrThrow()
        assertEquals(mapOf("b" to 120L), decoded.positions)
    }
}
