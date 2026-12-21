package com.zemen.player.ui

import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import java.util.Locale

enum class TrackKind { Video, Audio, Text }

@Immutable
data class TrackChoice(
    val groupIndex: Int,
    val trackIndex: Int,
    val kind: TrackKind,
    val label: String,
    val language: String? = null,
    val isSelected: Boolean = false,
)

@Immutable
data class TrackChoices(
    val video: List<TrackChoice> = emptyList(),
    val audio: List<TrackChoice> = emptyList(),
    val text: List<TrackChoice> = emptyList(),
    val captionsEnabled: Boolean = true,
) {
    val hasTextTracks: Boolean get() = text.isNotEmpty()
}

@androidx.annotation.OptIn(UnstableApi::class)
fun buildTrackChoices(tracks: Tracks, parameters: TrackSelectionParameters): TrackChoices {
    val video = mutableListOf<TrackChoice>()
    val audio = mutableListOf<TrackChoice>()
    val text = mutableListOf<TrackChoice>()

    tracks.groups.forEachIndexed { groupIndex, group ->
        val kind = when (group.type) {
            C.TRACK_TYPE_VIDEO -> TrackKind.Video
            C.TRACK_TYPE_AUDIO -> TrackKind.Audio
            C.TRACK_TYPE_TEXT -> TrackKind.Text
            else -> null
        } ?: return@forEachIndexed

        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSupported(trackIndex)) continue
            val format = group.getTrackFormat(trackIndex)
            val choice = TrackChoice(
                groupIndex = groupIndex,
                trackIndex = trackIndex,
                kind = kind,
                label = when (kind) {
                    TrackKind.Video -> qualityLabel(format)
                    TrackKind.Audio -> audioLabel(format)
                    TrackKind.Text -> captionLabel(format)
                },
                language = format.language,
                isSelected = group.isTrackSelected(trackIndex),
            )
            when (kind) {
                TrackKind.Video -> video += choice
                TrackKind.Audio -> audio += choice
                TrackKind.Text -> text += choice
            }
        }
    }

    return TrackChoices(
        video = video,
        audio = audio,
        text = text,
        captionsEnabled = C.TRACK_TYPE_TEXT !in parameters.disabledTrackTypes,
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
fun qualityLabel(format: Format): String {
    val height = format.height.takeIf { it > 0 }
    val resolution = height?.let { "${it}p" } ?: format.label ?: "Track"
    val rate = format.bitrate.takeIf { it > 0 }?.let { " · ${formatBitrate(it)}" }.orEmpty()
    return resolution + rate
}

fun audioLabel(format: Format): String {
    val name = languageName(format.language) ?: format.label ?: "Audio"
    val codec = codecName(format.sampleMimeType)
    val channels = when (format.channelCount) {
        1 -> "mono"
        2 -> "stereo"
        in 3..Int.MAX_VALUE -> "${format.channelCount} ch"
        else -> null
    }
    return listOfNotNull(name, codec, channels).joinToString(" · ")
}

fun captionLabel(format: Format): String {
    val name = languageName(format.language) ?: format.label ?: "Captions"
    val forced = if ((format.selectionFlags and C.SELECTION_FLAG_FORCED) != 0) " · forced" else ""
    return name + forced
}

fun formatBitrate(bitsPerSecond: Int): String = when {
    bitsPerSecond >= 1_000_000 -> String.format(Locale.US, "%.1f Mbps", bitsPerSecond / 1_000_000f)
    bitsPerSecond >= 1_000 -> "${bitsPerSecond / 1_000} kbps"
    else -> "$bitsPerSecond bps"
}

fun languageName(language: String?): String? {
    if (language.isNullOrBlank() || language == "und") return null
    val display = Locale.forLanguageTag(language).getDisplayName(Locale.ENGLISH)
    return display.ifBlank { language }
}

@androidx.annotation.OptIn(UnstableApi::class)
fun codecName(mimeType: String?): String? = when (mimeType) {
    MimeTypes.VIDEO_H264 -> "H.264"
    MimeTypes.VIDEO_H265 -> "H.265"
    MimeTypes.VIDEO_VP9 -> "VP9"
    MimeTypes.VIDEO_AV1 -> "AV1"
    MimeTypes.AUDIO_AAC -> "AAC"
    MimeTypes.AUDIO_MPEG -> "MP3"
    MimeTypes.AUDIO_OPUS -> "Opus"
    MimeTypes.AUDIO_VORBIS -> "Vorbis"
    MimeTypes.AUDIO_FLAC -> "FLAC"
    MimeTypes.AUDIO_ALAC -> "ALAC"
    MimeTypes.AUDIO_RAW -> "PCM"
    else -> null
}
