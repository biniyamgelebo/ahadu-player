package com.ahadu.player.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

val LocalLiteMode = compositionLocalOf { false }

/** True when the system animation scale is 0 (developer setting or accessibility), or Lite mode is on. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val liteMode = LocalLiteMode.current
    val systemReduced = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    return systemReduced || liteMode
}
