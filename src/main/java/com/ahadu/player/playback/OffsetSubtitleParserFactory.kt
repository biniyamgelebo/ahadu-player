package com.ahadu.player.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.Consumer
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser

/**
 * Wraps Media3's subtitle parsers and shifts every cue by a configurable offset.
 * The offset is read on every parse call so adjusting it while watching only
 * needs the current subtitle stream to be re-parsed (via a seek).
 */
@UnstableApi
class OffsetSubtitleParserFactory(
    private val offsetMsProvider: () -> Long,
    private val delegate: SubtitleParser.Factory = DefaultSubtitleParserFactory(),
) : SubtitleParser.Factory {

    override fun supportsFormat(format: Format): Boolean = delegate.supportsFormat(format)

    override fun getCueReplacementBehavior(format: Format): Int =
        delegate.getCueReplacementBehavior(format)

    override fun create(format: Format): SubtitleParser =
        OffsetSubtitleParser(delegate.create(format), offsetMsProvider)
}

@UnstableApi
private class OffsetSubtitleParser(
    private val delegate: SubtitleParser,
    private val offsetMsProvider: () -> Long,
) : SubtitleParser {

    override fun parse(
        data: ByteArray,
        offset: Int,
        length: Int,
        outputOptions: SubtitleParser.OutputOptions,
        output: Consumer<CuesWithTiming>,
    ) {
        val shiftUs = offsetMsProvider() * 1_000L
        delegate.parse(data, offset, length, outputOptions) { cues ->
            if (shiftUs == 0L || cues.startTimeUs == C.TIME_UNSET) {
                output.accept(cues)
                return@parse
            }
            val shifted = cues.startTimeUs + shiftUs
            if (shifted < 0L) {
                val duration = if (cues.durationUs == C.TIME_UNSET) {
                    C.TIME_UNSET
                } else {
                    (cues.durationUs + shifted).coerceAtLeast(0L)
                }
                if (duration == 0L) return@parse
                output.accept(CuesWithTiming(cues.cues, 0L, duration))
            } else {
                output.accept(CuesWithTiming(cues.cues, shifted, cues.durationUs))
            }
        }
    }

    override fun reset() = delegate.reset()

    override fun getCueReplacementBehavior(): Int = delegate.getCueReplacementBehavior()
}
