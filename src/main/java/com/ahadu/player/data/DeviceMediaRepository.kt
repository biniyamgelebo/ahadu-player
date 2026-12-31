package com.ahadu.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class DeviceMedia(
    val videos: List<MediaTrack> = emptyList(),
    val audio: List<MediaTrack> = emptyList(),
)

/** Reads the user's video and audio library from MediaStore. */
class DeviceMediaRepository(private val context: Context) {

    suspend fun load(): DeviceMedia = coroutineScope {
        val videos = async(Dispatchers.IO) { queryVideos() }
        val audio = async(Dispatchers.IO) { queryAudio() }
        DeviceMedia(videos = videos.await(), audio = audio.await())
    }

    suspend fun loadVideos(): List<MediaTrack> = withContext(Dispatchers.IO) { queryVideos() }

    suspend fun loadAudio(): List<MediaTrack> = withContext(Dispatchers.IO) { queryAudio() }

    private fun queryVideos(): List<MediaTrack> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val folderColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.RELATIVE_PATH
        } else {
            MediaStore.Video.Media.DATA
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_ADDED,
            folderColumn,
        )
        val tracks = mutableListOf<MediaTrack>()
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val folderIndex = cursor.getColumnIndexOrThrow(folderColumn)
                while (cursor.moveToNext()) {
                    val uri = ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
                    val displayName = cursor.getString(nameColumn) ?: "Video"
                    val rawFolder = cursor.getString(folderIndex)
                    tracks += MediaTrack(
                        id = uri.toString(),
                        uri = uri.toString(),
                        title = displayName.substringBeforeLast('.'),
                        mimeType = cursor.getString(mimeColumn),
                        kind = MediaKind.Video,
                        durationMs = cursor.getLong(durationColumn).takeIf { it > 0 },
                        folder = folderName(rawFolder),
                        dateAddedMs = cursor.getLong(dateColumn).takeIf { it > 0 }?.times(1000),
                        restoreDisplayName = displayName,
                        restoreRelativePath = rawFolder?.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q },
                    )
                }
            }
        }
        return tracks
    }

    private fun queryAudio(): List<MediaTrack> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val folderColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            folderColumn,
        )
        val tracks = mutableListOf<MediaTrack>()
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val folderIndex = cursor.getColumnIndexOrThrow(folderColumn)
                while (cursor.moveToNext()) {
                    val uri = ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
                    val albumId = cursor.getLong(albumIdColumn)
                    tracks += MediaTrack(
                        id = uri.toString(),
                        uri = uri.toString(),
                        title = cursor.getString(titleColumn)
                            ?: cursor.getString(nameColumn)?.substringBeforeLast('.')
                            ?: "Audio",
                        artist = cursor.getString(artistColumn).cleanTag(),
                        album = cursor.getString(albumColumn).cleanTag(),
                        artworkUri = ContentUris
                            .withAppendedId(ALBUM_ART_URI, albumId)
                            .toString()
                            .takeIf { albumId > 0 },
                        mimeType = cursor.getString(mimeColumn),
                        kind = MediaKind.Audio,
                        durationMs = cursor.getLong(durationColumn).takeIf { it > 0 },
                        folder = folderName(cursor.getString(folderIndex)),
                        dateAddedMs = cursor.getLong(dateColumn).takeIf { it > 0 }?.times(1000),
                        restoreDisplayName = cursor.getString(nameColumn),
                        restoreRelativePath = cursor.getString(folderIndex)
                            ?.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q },
                    )
                }
            }
        }
        return tracks
    }

    /** The library id of a picked document, matched by file name and size. */
    suspend fun findLibraryId(document: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
            val (name, size) = context.contentResolver.query(document, columns, null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) to it.getLong(1) else null
            } ?: return@runCatching null
            val collections = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                listOf(
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
                )
            } else {
                listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
            }
            collections.firstNotNullOfOrNull { collection ->
                context.contentResolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.SIZE} = ?",
                    arrayOf(name, size.toString()),
                    null,
                )?.use {
                    if (it.moveToFirst()) ContentUris.withAppendedId(collection, it.getLong(0)).toString() else null
                }
            }
        }.getOrNull()
    }

    companion object {
        private val ALBUM_ART_URI: Uri = Uri.parse("content://media/external/audio/albumart")

        private fun folderName(path: String?): String? {
            if (path.isNullOrBlank()) return null
            val trimmed = path.trimEnd('/')
            val candidate = if (trimmed.contains('.')) trimmed.substringBeforeLast('/') else trimmed
            return candidate.substringAfterLast('/').ifBlank { null }
        }
    }
}
