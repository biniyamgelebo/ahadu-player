package com.ahadu.player.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** A named marker on the timeline, rendered on the seek bar. */
@Immutable
@Serializable
data class Chapter(
    val startMs: Long,
    val title: String,
)

/** A subtitle/caption track that is sideloaded next to the main media. */
@Immutable
@Serializable
data class SubtitleSpec(
    val uri: String,
    val mimeType: String,
    val language: String? = null,
    val label: String? = null,
    val isForced: Boolean = false,
)

/** Content protection configuration passed through to [androidx.media3.common.MediaItem]. */
@Immutable
@Serializable
data class DrmSpec(
    val licenseUri: String,
    val uuid: String = WIDEVINE_UUID,
    val licenseHeaders: Map<String, String> = emptyMap(),
    val multiSession: Boolean = false,
) {
    companion object {
        const val WIDEVINE_UUID: String = "edef8ba9-79d6-4ace-a3c8-27dcd51d21ed"
        const val PLAYREADY_UUID: String = "9a04f079-9840-4286-ab92-e65be0885f95"
        const val CLEARKEY_UUID: String = "e2719d58-a985-b3c9-781a-b030af78d30e"
    }
}

/** Optional hint used by the UI before a stream has been opened. */
@Serializable
enum class MediaKind { Video, Audio }

/**
 * Everything the app knows about one playable item. It is self contained so it
 * can be persisted (queue, resume) and attached to the player as metadata.
 */
@Immutable
@Serializable
data class MediaTrack(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val artworkUri: String? = null,
    val mimeType: String? = null,
    val kind: MediaKind? = null,
    val isLive: Boolean = false,
    val durationMs: Long? = null,
    val folder: String? = null,
    val dateAddedMs: Long? = null,
    val subtitles: List<SubtitleSpec> = emptyList(),
    val drm: DrmSpec? = null,
    val chapters: List<Chapter> = emptyList(),
    /** Shared-storage destination metadata retained while this item is in Private. */
    val restoreDisplayName: String? = null,
    val restoreRelativePath: String? = null,
)

/** MediaStore reports missing tags as "<unknown>"; treat those as absent. */
fun String?.cleanTag(): String? = this?.trim()?.takeIf {
    it.isNotEmpty() &&
        !it.equals("<unknown>", ignoreCase = true) &&
        !it.equals("unknown", ignoreCase = true) &&
        !it.equals("unknown artist", ignoreCase = true) &&
        !it.equals("unknown album", ignoreCase = true)
}
