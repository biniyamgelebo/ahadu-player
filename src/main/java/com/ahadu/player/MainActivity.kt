package com.ahadu.player

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ahadu.player.data.LocalNetwork
import kotlinx.coroutines.launch
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.data.ThemeMode
import com.ahadu.player.ui.AhaduPlayerRoot
import com.ahadu.player.ui.theme.AhaduPlayerTheme
import com.ahadu.player.ui.theme.parseHexColor

class MainActivity : FragmentActivity() {

    private val viewModel: PlayerViewModel by viewModels()
    private var inPip by mutableStateOf(false)

    private val localNetworkPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            viewModel.onLocalNetworkPermissionResult(granted)
            val message = if (granted) "Local network access allowed."
            else "Local network access is off, so sources on your network won't load."
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var ready by remember { mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                // Let the lightweight shell paint before mounting the full UI tree.
                androidx.compose.runtime.withFrameNanos { }
                androidx.compose.runtime.withFrameNanos { }
                ready = true
            }
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            if (!ready) {
                AhaduPlayerTheme(
                    darkTheme = systemDark,
                    accent = com.ahadu.player.data.Accent.Violet,
                    customColors = null,
                    dynamicColor = true,
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(androidx.compose.material3.MaterialTheme.colorScheme.background)
                    )
                }
            } else {
                val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
                val settings = settingsState.settings
                val dark = when (settings.themeMode) {
                    ThemeMode.System -> systemDark
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                }
                val customColors = settings.customAccent?.let { custom ->
                    val primary = parseHexColor(custom.primary) ?: return@let null
                    val secondary = parseHexColor(custom.secondary) ?: return@let null
                    primary to secondary
                }
                AhaduPlayerTheme(
                    darkTheme = dark,
                    accent = settings.accent,
                    customColors = customColors,
                    dynamicColor = settings.dynamicColor,
                ) {
                    AhaduPlayerRoot(viewModel = viewModel, inPip = inPip)
                }
                androidx.compose.runtime.LaunchedEffect(dark) {
                    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.localNetworkRequest.collect {
                    localNetworkPermission.launch(LocalNetwork.PERMISSION)
                }
            }
        }
        window.decorView.postDelayed({
            if (savedInstanceState == null) handleIntent(intent)
            requestWritePermissionIfNeeded()
            requestNotificationPermissionIfNeeded()
        }, 900)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val uri = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        } ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        viewModel.addLocalFile(uri)
    }

    /** Android 10 and older need write access to delete or rename media files. */
    private fun requestWritePermissionIfNeeded() {
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.Q) return
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) return
        if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) return
        requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 2)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = viewModel.uiState.value
        if (state.hasVideo && state.isPlaying && viewModel.playerVisible.value &&
            state.mediaId !in viewModel.privateIds.value
        ) enterPip()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val state = viewModel.uiState.value
        val width = state.videoWidth
        val height = state.videoHeight
        val rawRatio = if (width > 0 && height > 0) width.toFloat() / height else 16f / 9f
        val ratio = when {
            rawRatio > 2.39f -> Rational(239, 100)
            rawRatio < 0.42f -> Rational(42, 100)
            width > 0 && height > 0 -> Rational(width, height)
            else -> Rational(16, 9)
        }
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .build()
        runCatching { enterPictureInPictureMode(params) }
    }
}
