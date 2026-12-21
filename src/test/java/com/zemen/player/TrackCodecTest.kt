package com.zemen.player

import androidx.media3.common.MimeTypes
import com.zemen.player.data.Chapter
import com.zemen.player.data.DrmSpec
import com.zemen.player.data.MediaKind
import com.zemen.player.data.MediaTrack
import com.zemen.player.data.SavedQueue
import com.zemen.player.data.SubtitleSpec
import com.zemen.player.data.TrackCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackCodecTest {

    private val richTrack = MediaTrack(
        id = "demo-1",
        uri = "https://example.com/stream.m3u8?token=abc",
        title = "Big Buck Bunny",
        artist = "Blender Foundation",
        album = "HLS · adaptive",
        artworkUri = "https://example.com/art.jpg",
        mimeType = MimeTypes.APPLICATION_M3U8,
        kind = MediaKind.Video,
        isLive = false,
        subtitles = listOf(
            SubtitleSpec("asset:///captions/demo_en.vtt", MimeTypes.TEXT_VTT, "en", "English"),
            SubtitleSpec("https://example.com/forced.vtt", MimeTypes.TEXT_VTT, "am", "አማርኛ", isForced = true),
        ),
        drm = DrmSpec(
            licenseUri = "https://example.com/license",
            licenseHeaders = mapOf("Authorization" to "Bearer token"),
            multiSession = true,
        ),
        chapters = listOf(Chapter(0, "Opening"), Chapter(60_000, "The meadow")),
    )

    @Test
    fun `track round-trips through json`() {
        val decoded = TrackCodec.decode(TrackCodec.encode(richTrack))
        assertEquals(richTrack, decoded)
    }

    @Test
    fun `minimal track round-trips with defaults`() {
        val minimal = MediaTrack(id = "a", uri = "https://example.com/a.mp3", title = "Song")
        assertEquals(minimal, TrackCodec.decode(TrackCodec.encode(minimal)))
    }

    @Test
    fun `invalid json decodes to null`() {
        assertNull(TrackCodec.decode("not json"))
        assertNull(TrackCodec.decode("""{"title":"missing id and uri"}"""))
    }

    @Test
    fun `queue round-trips`() {
        val saved = SavedQueue(
            items = listOf(richTrack, MediaTrack("b", "https://example.com/b.mp4", "Second")),
            index = 1,
            positionMs = 42_000,
        )
        assertEquals(saved, TrackCodec.decodeQueue(TrackCodec.encodeQueue(saved)))
    }

    @Test
    fun `subtitle mime types are detected from file names`() {
        assertEquals(MimeTypes.TEXT_VTT, TrackCodec.subtitleMimeType("captions.vtt"))
        assertEquals(MimeTypes.APPLICATION_SUBRIP, TrackCodec.subtitleMimeType("Movie.srt"))
        assertEquals(MimeTypes.APPLICATION_TTML, TrackCodec.subtitleMimeType("subs.TTML"))
        assertEquals(MimeTypes.TEXT_SSA, TrackCodec.subtitleMimeType("styles.ass"))
        assertNull(TrackCodec.subtitleMimeType("video.mp4"))
        assertNull(TrackCodec.subtitleMimeType("no-extension"))
    }
}
