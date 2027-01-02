package com.ahadu.player.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.app.Activity
import android.app.KeyguardManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import java.io.File
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.data.StorageAccess
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush

/** PIN- or biometric-gated library for private app-storage copies and hidden streams. */
@Composable
fun PrivateScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pinState by viewModel.privatePinState.collectAsStateWithLifecycle()
    val pinHash = pinState.hash
    val privateIds by viewModel.privateIds.collectAsStateWithLifecycle()
    val biometricUnlockEnabled by viewModel.biometricUnlockEnabled.collectAsStateWithLifecycle()
    val device by viewModel.deviceMedia.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val addFiles = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    // Private imports only read from the selected document. Asking
                    // for write access can make read-only cloud providers reject the grant.
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
        viewModel.importPrivateFiles(uris)
    }
    var unlocked by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingUnhide by remember { mutableStateOf<List<MediaTrack>?>(null) }

    var changingPin by remember { mutableStateOf(false) }
    var verifyingPin by remember { mutableStateOf(false) }
    var biometricAvailable by remember(context) {
        mutableStateOf(hasBiometricEnrolled(context))
    }
    var mediaManagementEnabled by remember(context) {
        mutableStateOf(StorageAccess.hasSilentFileAccess(context))
    }
    // Clear stale private queue items when entering (including returning from
    // the full player). Do not clear on dispose: opening the full player from
    // this screen temporarily removes PrivateScreen from the composition.
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.unloadPrivateItems()
    }
    // Keep unlocked private items out of screenshots and the recent apps preview.
    androidx.compose.runtime.DisposableEffect(unlocked) {
        val window = context.findFragmentActivity()?.window
        val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
        val wasAlreadySecure = window?.let {
            (it.attributes.flags and flag) != 0
        } == true
        if (unlocked) window?.addFlags(flag)
        onDispose {
            // Do not clear a security flag that another screen/component owned.
            if (unlocked && !wasAlreadySecure) window?.clearFlags(flag)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        unlocked = false
        viewModel.unloadPrivateItems()
        pin = ""
        confirmPin = ""
        error = null
        changingPin = false
    }
    androidx.compose.runtime.LaunchedEffect(unlocked, settings.privateAutoLockMinutes) {
        val minutes = settings.privateAutoLockMinutes
        if (unlocked && minutes > 0) {
            kotlinx.coroutines.delay(minutes * 60_000L)
            unlocked = false
            viewModel.unloadPrivateItems()
            pin = ""
            confirmPin = ""
            error = null
            changingPin = false
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        biometricAvailable = hasBiometricEnrolled(context)
        mediaManagementEnabled = StorageAccess.hasSilentFileAccess(context)
    }
    val confirmDevice = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pin = ""
            confirmPin = ""
            error = null
            changingPin = true
        }
    }
    val legacyStoragePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val waiting = pendingUnhide
        pendingUnhide = null
        if (granted && waiting != null) viewModel.unhidePrivate(waiting)
        else if (!granted) error = "Storage access is needed to restore this file"
    }

    fun unhide(tracks: List<MediaTrack>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingUnhide = tracks
            legacyStoragePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            viewModel.unhidePrivate(tracks)
        }
    }

    val privateTracks = remember(privateIds, device, localTracks) {
        (localTracks + device.videos + device.audio)
            .filter { it.id in privateIds }
            .distinctBy { it.id }
    }
    val tracksToStore = remember(privateTracks) {
        privateTracks.filter { it.needsPrivateStorageMove(context) }
    }

    Column(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                .padding(horizontal = 20.dp),
        ) {
            SubScreenHeader(
                "Private",
                onBack = {
                    viewModel.unloadPrivateItems()
                    onBack()
                },
                subtitle = "Keep selected files locked and out of sight",
            )
        }
        androidx.compose.material3.HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.10f),
        )
        Column(
            Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
            border = androidx.compose.foundation.BorderStroke(1.dp, glassBorderBrush()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .background(glassSheenBrush())
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary,
                                    MaterialTheme.colorScheme.tertiary,
                                )
                            )
                        )
                        .background(glassSheenBrush()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Your private space", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Keep personal files hidden inside Ahadu. Unhide anything you want to keep before uninstalling or clearing app data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        when {
            !pinState.loaded -> PinCard(
                title = "Getting Private ready",
                subtitle = "Checking your security settings…",
                icon = Icons.Rounded.Lock,
            ) {
                Text("Just a moment…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            pinHash == null || changingPin -> PinCard(
                title = if (changingPin) "Change your PIN" else "Create a PIN",
                subtitle = if (changingPin) "Choose a new 4–8 digit PIN." else "Create a 4–8 digit PIN to protect your private files.",
                icon = Icons.Rounded.Lock,
            ) {
                PinField(pin, { pin = it }, "New PIN")
                PinField(confirmPin, { confirmPin = it }, "Confirm PIN")
                error?.let { ErrorText(it) }
                Spacer(Modifier.height(10.dp))
                var savingPin by remember { mutableStateOf(false) }
                Button(
                    onClick = {
                        error = when {
                            pin.length !in 4..8 || pin.any { !it.isDigit() } -> "Use 4–8 digits"
                            pin != confirmPin -> "The PINs don't match"
                            else -> null
                        }
                        if (error == null && !savingPin) {
                            savingPin = true
                            viewModel.setPin(pin) { saved ->
                                savingPin = false
                                if (saved) {
                                    pin = ""
                                    confirmPin = ""
                                    error = null
                                    unlocked = true
                                    changingPin = false
                                } else {
                                    error = "Couldn't save your PIN. Please try again."
                                }
                            }
                        }
                    },
                    enabled = pin.length in 4..8 && pin.all { it.isDigit() } && pin == confirmPin && !savingPin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) { Text(if (savingPin) "Saving…" else "Save PIN") }
                if (changingPin) {
                    TextButton(onClick = { changingPin = false; pin = ""; confirmPin = ""; error = null }) {
                        Text("Cancel")
                    }
                }
            }

            !unlocked -> PinCard(
                title = "Unlock Private",
                subtitle = "Enter your PIN to see your private files.",
                icon = Icons.Rounded.VisibilityOff,
            ) {
                if (biometricUnlockEnabled && biometricAvailable) {
                    OutlinedButton(
                        onClick = {
                            val activity = context.findFragmentActivity()
                            if (activity == null) {
                                error = "Biometric unlock isn't available right now. Please use your PIN."
                            } else {
                                authenticateWithBiometrics(
                                    activity = activity,
                                    onSuccess = {
                                        pin = ""
                                        error = null
                                        unlocked = true
                                    },
                                    onError = { error = it },
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) { Text("Use fingerprint or face") }
                    Spacer(Modifier.height(8.dp))
                }
                PinField(pin, { pin = it }, "PIN")
                error?.let { ErrorText(it) }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (!verifyingPin) {
                            verifyingPin = true
                            viewModel.verifyPin(pin) { message ->
                                verifyingPin = false
                                unlocked = message == null
                                error = message
                                pin = ""
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    enabled = pin.length in 4..8 && pin.all(Char::isDigit) && !verifyingPin,
                ) { Text(if (verifyingPin) "Checking…" else "Unlock") }
                TextButton(
                    onClick = {
                        val keyguard = context.getSystemService(KeyguardManager::class.java)
                        @Suppress("DEPRECATION")
                        val intent = keyguard.createConfirmDeviceCredentialIntent(
                            "Reset PIN",
                            "Confirm your phone's screen lock",
                        )
                        if (intent == null) error = "Set up a screen lock on your phone first, then try again."
                        else confirmDevice.launch(intent)
                    },
                ) { Text("Forgot PIN? Reset it") }
            }

            else -> Column {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !mediaManagementEnabled) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, glassBorderBrush()),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    ) {
                        Column(
                            Modifier
                                .background(glassSheenBrush())
                                .padding(14.dp),
                        ) {
                            Text(
                                "Allow file access once",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Allow file access once so moving and managing files feels smoother.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (!StorageAccess.openSilentAccessSettings(context)) {
                                        error = "Open Settings → Special app access → All files access (or Media management) and allow Ahadu."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Allow in Settings") }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${privateTracks.size} private ${if (privateTracks.size == 1) "item" else "items"}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            unlocked = false
                            viewModel.unloadPrivateItems()
                        },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
                    ) {
                        Row(
                            Modifier
                                .background(glassSheenBrush())
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lock", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, glassBorderBrush()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Row(
                        Modifier
                            .background(glassSheenBrush())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Biometric unlock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                when {
                                    biometricAvailable -> "Use your phone’s fingerprint or face"
                                    biometricUnlockEnabled -> "No enrolled biometric is available. Use your PIN."
                                    else -> "Set up fingerprint or face unlock in phone settings first."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = biometricUnlockEnabled,
                            onCheckedChange = viewModel::setBiometricUnlockEnabled,
                            enabled = biometricAvailable || biometricUnlockEnabled,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = { addFiles.launch(arrayOf("video/*", "audio/*")) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add files", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                    }
                    if (privateTracks.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { unhide(privateTracks) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
                        ) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Unhide all", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    OutlinedButton(
                        onClick = { changingPin = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Change PIN", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (tracksToStore.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { viewModel.securePrivateFiles(tracksToStore) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                            Text("Move ${tracksToStore.size} ${if (tracksToStore.size == 1) "file" else "files"} to Private")
                    }
                }
                if (privateTracks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, glassBorderBrush()),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            Modifier
                                .background(glassSheenBrush())
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("No private files yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "To add something here, open Videos or Music, tap ⋮ on an item, then choose \"Move to private\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                if (privateTracks.isNotEmpty()) {
                    PrivateFileManager(privateTracks, viewModel, onUnhide = ::unhide)
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        }
    }
}

private fun hasBiometricEnrolled(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
        BiometricManager.BIOMETRIC_SUCCESS

private fun Context.findFragmentActivity(): FragmentActivity? {
    var current = this
    while (true) {
        if (current is FragmentActivity) return current
        current = (current as? ContextWrapper)?.baseContext ?: return null
    }
}

private fun authenticateWithBiometrics(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED
                ) onError(errString.toString())
            }
        },
    )
    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock Private folder")
        .setSubtitle("Use your fingerprint or face")
        .setNegativeButtonText("Use PIN")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        .build()
    prompt.authenticate(promptInfo)
}

@Composable
private fun PinCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, glassBorderBrush()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .background(glassSheenBrush())
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(1.dp, glassBorderBrush(0.7f)),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(
        message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(top = 4.dp),
    )
}


@Composable
private fun PinField(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { candidate ->
            if (candidate.length <= 8 && candidate.all(Char::isDigit)) onValueChange(candidate)
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
    )
}

private fun MediaTrack.needsPrivateStorageMove(context: Context): Boolean {
    val source = Uri.parse(uri)
    if (!source.scheme.equals("content", true) && !source.scheme.equals("file", true)) return false
    val privateRoot = File(context.filesDir, "private_media")
    val path = source.path ?: return true
    return runCatching {
        !File(path).canonicalPath.startsWith(privateRoot.canonicalPath + File.separator)
    }.getOrDefault(true)
}
