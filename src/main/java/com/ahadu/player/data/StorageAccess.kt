package com.ahadu.player.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

/**
 * Central helper for silent direct file moves, renames, and deletes.
 *
 * On Android 11+ (API 30+), granting "All files access" (MANAGE_EXTERNAL_STORAGE)
 * once lets Ahadu move, rename, and delete media directly without per-file system
 * confirmation dialogs. On Android 12+ (API 31+), MANAGE_MEDIA is also respected.
 */
object StorageAccess {

    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    fun hasManageMedia(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)

    fun hasSilentFileAccess(context: Context): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
            hasAllFilesAccess() || hasManageMedia(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> false
        else -> ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** Launches the one-time system screen to grant All files access on Android 11+. */
    fun openAllFilesAccessSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val scoped = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(scoped) }.isSuccess
        if (launched) return true
        val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    /** Opens the Android 12+ Media Management access screen if available. */
    fun openManageMediaSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val intent = Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** Opens whichever silent-access settings screen this Android version supports. */
    fun openSilentAccessSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && openManageMediaSettings(context)) {
            return true
        }
        return openAllFilesAccessSettings(context)
    }

    private fun volumeRootForName(volumeName: String?): File? {
        val primary = Environment.getExternalStorageDirectory()
        if (volumeName.isNullOrBlank() ||
            volumeName == "external" ||
            volumeName == "external_primary"
        ) return primary
        val secondary = File("/storage", volumeName)
        return secondary.takeIf { it.isDirectory } ?: primary
    }

    /** Resolves the real filesystem path for a MediaStore or file:// URI when available. */
    fun resolveFilePath(context: Context, uri: Uri): String? = when (uri.scheme) {
        "file" -> uri.path
        "content" -> runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cols = arrayOf(
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    MediaStore.MediaColumns.VOLUME_NAME,
                )
                val resolved = context.contentResolver.query(uri, cols, null, null, null)?.use { c ->
                    if (!c.moveToFirst()) return@use null
                    val name = c.getString(0)
                    val relPath = c.getString(1)
                    val volume = c.getString(2)
                    if (name.isNullOrBlank() || relPath == null) return@use null
                    val root = volumeRootForName(volume) ?: return@use null
                    File(root, relPath + name).absolutePath
                }
                if (!resolved.isNullOrBlank()) return@runCatching resolved
            }
            @Suppress("DEPRECATION")
            val col = MediaStore.MediaColumns.DATA
            context.contentResolver.query(uri, arrayOf(col), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        else -> null
    }

    /** Deletes a media file directly without per-file prompts when access is granted. */
    fun deleteDirect(context: Context, uri: Uri): Boolean {
        val path = resolveFilePath(context, uri)
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.exists() && file.delete()) {
                runCatching { context.contentResolver.delete(uri, null, null) }
                MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
                return true
            }
        }
        return runCatching {
            context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    private fun cleanRelativePath(raw: String): String? {
        val pieces = raw.trim().replace('\\', '/').trim('/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (pieces.any { it == "." || it == ".." || it.contains(':') || it.contains('\u0000') }) return null
        return pieces.takeIf { it.isNotEmpty() }?.joinToString("/")
    }

    private suspend fun awaitScan(context: Context, paths: Array<String>) {
        withTimeoutOrNull(5_000L) {
            suspendCancellableCoroutine { continuation ->
                MediaScannerConnection.scanFile(context, paths, null) { _, _ ->
                    if (continuation.isActive) continuation.resume(Unit)
                }
            }
        }
    }

    /**
     * Moves a MediaStore file into [targetRelativePath] (e.g. "Movies/Trips/")
     * without per-file confirmation when silent access is granted.
     * The destination stays on the same storage volume as the source.
     */
    suspend fun moveDirect(
        context: Context,
        uri: Uri,
        targetRelativePath: String,
    ): DirectMoveResult {
        if (!hasSilentFileAccess(context)) return DirectMoveResult(false)
        val cleanRel = cleanRelativePath(targetRelativePath) ?: return DirectMoveResult(false)

        // With Media management access (or for files Ahadu owns) MediaStore
        // can move the item silently while keeping its row and URI intact.
        if (!hasAllFilesAccess()) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return DirectMoveResult(false)
            val movedByStore = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$cleanRel/")
                }
                context.contentResolver.update(uri, values, null, null) > 0
            }.getOrDefault(false)
            return DirectMoveResult(moved = movedByStore)
        }

        val sourcePath = resolveFilePath(context, uri) ?: return DirectMoveResult(false)
        val sourceFile = File(sourcePath)
        if (!sourceFile.isFile) return DirectMoveResult(false)

        val volumeRoot = volumeRootFor(sourceFile) ?: return DirectMoveResult(false)
        val destDir = File(volumeRoot, cleanRel)
        val rootCanonical = runCatching { volumeRoot.canonicalFile }.getOrNull() ?: return DirectMoveResult(false)
        val destCanonical = runCatching { destDir.canonicalFile }.getOrNull() ?: return DirectMoveResult(false)
        if (destCanonical != rootCanonical &&
            !destCanonical.path.startsWith(rootCanonical.path + File.separator)
        ) return DirectMoveResult(false)
        if (!destDir.exists() && !destDir.mkdirs()) return DirectMoveResult(false)

        val sameName = File(destDir, sourceFile.name)
        val sameLocation = runCatching {
            sameName.canonicalPath == sourceFile.canonicalPath
        }.getOrDefault(false)
        val renamedForCollision = !sameLocation && sameName.exists()
        val destFile = if (renamedForCollision) uniqueDestinationFile(destDir, sourceFile.name) else sameName
        if (sameLocation) {
            return DirectMoveResult(true, destFile.absolutePath, destFile.name, false)
        }

        val moved = try {
            if (sourceFile.renameTo(destFile)) {
                true
            } else {
                // Cross-volume fallback: copy first and only delete the source
                // once the full copy is verified. If deletion fails, roll back
                // the copy so the user never ends up with two files.
                sourceFile.copyTo(destFile, overwrite = false)
                if (destFile.exists() && destFile.length() == sourceFile.length() && sourceFile.delete()) {
                    true
                } else {
                    runCatching { destFile.delete() }
                    false
                }
            }
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            false
        }
        if (!moved) return DirectMoveResult(false)

        // Remove stale MediaStore entry for the old location and wait for the
        // moved file to be indexed before callers refresh the library.
        runCatching { context.contentResolver.delete(uri, null, null) }
        awaitScan(context, arrayOf(sourceFile.absolutePath, destFile.absolutePath))
        return DirectMoveResult(
            moved = true,
            destinationPath = destFile.absolutePath,
            destinationName = destFile.name,
            renamedForCollision = renamedForCollision,
        )
    }

    /** Resolves the storage volume root that contains [sourceFile]. */
    private fun volumeRootFor(sourceFile: File): File? {
        val canonical = runCatching { sourceFile.canonicalFile }.getOrNull() ?: sourceFile
        @Suppress("DEPRECATION")
        val primary = runCatching { Environment.getExternalStorageDirectory().canonicalFile }.getOrNull()
        if (primary != null && canonical.absolutePath.startsWith(primary.absolutePath + File.separator)) {
            return primary
        }
        val storage = File("/storage")
        val mediaRw = File("/mnt/media_rw")
        var current = canonical.parentFile
        while (current != null) {
            val parent = current.parentFile
            if (parent == storage || parent == mediaRw) return current
            current = parent
        }
        return null
    }

    /** Renames a media file without per-file prompts when silent access is granted. */
    suspend fun renameDirect(context: Context, uri: Uri, newFileName: String): Boolean {
        if (!hasSilentFileAccess(context)) return false
        val safeName = newFileName.trim().replace('/', '_').replace('\\', '_')
        if (safeName.isEmpty()) return false

        // Prefer MediaStore so the existing row/URI stays valid and no media scan is needed.
        val updatedByStore = runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
            }
            context.contentResolver.update(uri, values, null, null) > 0
        }.getOrDefault(false)
        if (updatedByStore) return true
        if (!hasAllFilesAccess()) return false

        val sourcePath = resolveFilePath(context, uri) ?: return false
        val sourceFile = File(sourcePath)
        val parent = sourceFile.parentFile ?: return false
        val destFile = File(parent, safeName)
        if (runCatching { sourceFile.canonicalPath == destFile.canonicalPath }.getOrDefault(false)) return true
        if (destFile.exists()) return false
        val renamed = runCatching { sourceFile.renameTo(destFile) }.getOrDefault(false)
        if (!renamed) return false
        runCatching { context.contentResolver.delete(uri, null, null) }
        awaitScan(context, arrayOf(sourceFile.absolutePath, destFile.absolutePath))
        return true
    }

    data class DirectMoveResult(
        val moved: Boolean,
        val destinationPath: String? = null,
        val destinationName: String? = null,
        val renamedForCollision: Boolean = false,
    )

    private fun uniqueDestinationFile(dir: File, name: String): File {
        val candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var index = 1
        while (index < 1000) {
            val nextName = if (ext.isEmpty()) "$base ($index)" else "$base ($index).$ext"
            val next = File(dir, nextName)
            if (!next.exists()) return next
            index++
        }
        return File(dir, "${System.currentTimeMillis()}_$name")
    }
}
