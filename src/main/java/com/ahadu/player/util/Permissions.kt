package com.ahadu.player.util

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Persists a document URI grant for as long as the app can keep it. Safely falls back
 * to read-only when a provider doesn't grant write access.
 */
fun Context.persistUriAccess(uri: Uri, write: Boolean = true) {
    val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
    val writeFlag = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    val attempts = if (write) listOf(read or writeFlag, read) else listOf(read)
    for (mode in attempts) {
        if (runCatching { contentResolver.takePersistableUriPermission(uri, mode) }.isSuccess) return
    }
}
