package com.zemen.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import com.zemen.player.ui.audioLabel
import com.zemen.player.ui.captionLabel
import com.zemen.player.ui.formatBitrate
import com.zemen.player.ui.languageName
import com.zemen.player.ui.qualityLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackOptionsTest {

    @Test
    fun `bitrates are human readable`() {
        assertEquals("2.5 Mbps", formatBitrate(2_500_000))
        assertEquals("128 kbps", formatBitrate(128_000))
        assertEquals("999 bps", formatBitrate(999))
    }

    @Test
    fun `video quality shows resolution`() {
        val format = Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_H264)
            .setHeight(720)
            .build()
        assertEquals("720p", qualityLabel(format))
    }

    @Test
    fun `video quality falls back to a label when height is missing`() {
        val format = Format.Builder().setLabel("Main camera").build()
        assertEquals("Main camera", qualityLabel(format))
    }

    @Test
    fun `audio label combines language codec and channels`() {
        val format = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_AAC)
            .setLanguage("en")
            .setChannelCount(2)
            .build()
        assertEquals("English · AAC · stereo", audioLabel(format))
    }

    @Test
    fun `caption label marks forced subtitles`() {
        val format = Format.Builder()
            .setLanguage("am")
            .setSelectionFlags(C.SELECTION_FLAG_FORCED)
            .build()
        assertEquals("Amharic · forced", captionLabel(format))
    }

    @Test
    fun `unknown languages are hidden`() {
        assertNull(languageName(null))
        assertNull(languageName("und"))
        assertEquals("English", languageName("en"))
    }
}
