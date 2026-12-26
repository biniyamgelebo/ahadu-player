package com.ahadu.player.data

import android.Manifest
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
import java.io.File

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

    /** Resolves the real filesystem path for a MediaStore or file:// URI when available. */
    fun resolveFilePath(context: Context, uri: Uri): String? = when (uri.scheme) {
        "file" -> uri.path
        "content" -> runCatching {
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

    /**
     * Moves a MediaStore file into [targetRelativePath] (e.g. "Movies/Trips/")
     * directly without per-file confirmation when All files access is granted.
     */
    fun moveDirect(
        context: Context,
        uri: Uri,
        targetRelativePath: String,
    ): Boolean {
        if (!hasAllFilesAccess()) return false
        val sourcePath = resolveFilePath(context, uri) ?: return false
        val sourceFile = File(sourcePath)
        if (!sourceFile.isFile) return false

        val cleanRel = targetRelativePath.trim().replace('\\', '/').trim('/')
        if (cleanRel.isEmpty()) return false

        @Suppress("DEPRECATION")
        val primaryRoot = Environment.getExternalStorageDirectory()
        val destDir = File(primaryRoot, cleanRel)
        if (!destDir.exists() && !destDir.mkdirs()) return false

        val destFile = uniqueDestinationFile(destDir, sourceFile.name)
        if (sourceFile.canonicalPath == destFile.canonicalPath) return true

        val moved = try {
            sourceFile.renameTo(destFile) || run {
                sourceFile.copyTo(destFile, overwrite = false)
                if (destFile.exists() && destFile.length() == sourceFile.length()) {
                    sourceFile.delete()
                } else {
                    destFile.delete()
                    false
                }
            }
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            false
        }
        if (!moved) return false

        // Remove stale MediaStore entry for the old location and index the moved file.
        runCatching { context.contentResolver.delete(uri, null, null) }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(sourceFile.absolutePath, destFile.absolutePath),
            null,
            null,
        )
        return true
    }

    /** Renames a media file directly without per-file prompts when All files access is granted. */
    fun renameDirect(context: Context, uri: Uri, newFileName: String): Boolean {
        if (!hasAllFilesAccess()) return false
        val sourcePath = resolveFilePath(context, uri) ?: return false
        val sourceFile = File(sourcePath)
        val parent = sourceFile.parentFile ?: return false
        val safeName = newFileName.trim().replace('/', '_').replace('\\', '_')
        if (safeName.isEmpty()) return false
        val destFile = File(parent, safeName)
        if (sourceFile.canonicalPath == destFile.canonicalPath) return true
        if (destFile.exists()) return false
        val renamed = runCatching { sourceFile.renameTo(destFile) }.getOrDefault(false)
        if (!renamed) return false
        runCatching { context.contentResolver.delete(uri, null, null) }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(sourceFile.absolutePath, destFile.absolutePath),
            null,
            null,
        )
        return true
    }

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
