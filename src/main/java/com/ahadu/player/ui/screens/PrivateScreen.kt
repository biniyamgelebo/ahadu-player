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
import android.security.keystore.KeyPermanentlyInvalidatedException
import java.util.Base64
import javax.crypto.Cipher
import com.ahadu.player.data.BiometricCrypto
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
    val biometricMarker by viewModel.biometricMarker.collectAsStateWithLifecycle()
    val device by viewModel.deviceMedia.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val iptvTracks by viewModel.iptvTracks.collectAsStateWithLifecycle()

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

    val privateTracks = remember(privateIds, device, localTracks, iptvTracks) {
        (localTracks + iptvTracks + device.videos + device.audio)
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
                "Private folder",
                onBack = {
                    viewModel.unloadPrivateItems()
                    onBack()
                },
                subtitle = "PIN or biometric-protected items",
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
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary,
                                )
                            )
                        ),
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
                    Text("Stored in app-private storage", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Private copies stay inside Ahadu. Items you move are removed from shared storage; files added from another app keep their original source. Uninstalling Ahadu or clearing its data deletes private copies, so unhide them first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        when {
            !pinState.loaded -> PinCard(
                title = "Loading private folder",
                subtitle = "Checking your security settings…",
                icon = Icons.Rounded.Lock,
            ) {
                Text("Please wait…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            pinHash == null || changingPin -> PinCard(
                title = if (changingPin) "Change your PIN" else "Create a PIN",
                subtitle = if (changingPin) "Choose a new PIN with 4–8 digits." else "Use 4–8 digits. You'll need it to open this folder again.",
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
                                    error = "Couldn't save the PIN. Please try again."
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
                title = "Enter your PIN",
                subtitle = "Unlock to see your hidden items.",
                icon = Icons.Rounded.VisibilityOff,
            ) {
                if (biometricUnlockEnabled && biometricAvailable) {
                    OutlinedButton(
                        onClick = {
                            val activity = context.findFragmentActivity()
                            val blob = biometricMarker?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
                            if (activity == null || blob == null) {
                                error = "Biometric unlock needs to be set up again. Use your PIN."
                            } else {
                                val cipher = try {
                                    BiometricCrypto.decryptCipher(blob)
                                } catch (_: KeyPermanentlyInvalidatedException) {
                                    viewModel.disableBiometricUnlock()
                                    error = "Biometric details changed on this phone. Set it up again or use your PIN."
                                    return@OutlinedButton
                                } catch (_: Exception) {
                                    error = "Biometric unlock is unavailable. Use your PIN."
                                    return@OutlinedButton
                                }
                                authenticateWithBiometrics(
                                    activity = activity,
                                    cipher = cipher,
                                    onSuccess = { authCipher ->
                                        val stored = biometricMarker?.let { Base64.getDecoder().decode(it) }
                                        val verified = stored != null && BiometricCrypto.decrypt(authCipher, stored)
                                        if (verified) {
                                            pin = ""
                                            error = null
                                            unlocked = true
                                        } else {
                                            error = "Biometric verification failed. Use your PIN."
                                        }
                                    },
                                    onError = { error = it },
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) { Text("Unlock with biometrics") }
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
                        if (intent == null) error = "Set up a phone screen lock first, then try again."
                        else confirmDevice.launch(intent)
                    },
                ) { Text("Forgot PIN?") }
            }

            else -> Column {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (mediaManagementEnabled) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                if (mediaManagementEnabled) "Direct file access enabled"
                                else "Allow file access once",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (mediaManagementEnabled) {
                                    "Ahadu can move, rename, and delete media directly without asking permission for every file."
                                } else {
                                    "Allow All files access once so Ahadu can move, rename, and delete media directly without asking every time."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!mediaManagementEnabled) {
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        if (!StorageAccess.openAllFilesAccessSettings(context)) {
                                            error = "Open Settings → Special app access → All files access and allow Ahadu."
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Allow once in Settings") }
                            }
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
                            "${privateTracks.size} hidden ${if (privateTracks.size == 1) "item" else "items"}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "Unhiding returns an item to your library. Stored files stay inside Ahadu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            unlocked = false
                            viewModel.unloadPrivateItems()
                        },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lock", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Biometric unlock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                when {
                                    biometricAvailable -> "Use your enrolled fingerprint to unlock securely"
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
                            onCheckedChange = { enable ->
                                if (!enable) {
                                    viewModel.disableBiometricUnlock()
                                } else {
                                    val activity = context.findFragmentActivity()
                                    if (activity == null) {
                                        error = "Biometric unlock is unavailable here."
                                    } else {
                                        val cipher = runCatching { BiometricCrypto.encryptCipher() }.getOrNull()
                                        if (cipher == null) {
                                            error = "Could not prepare biometric unlock. Try again."
                                        } else {
                                            authenticateWithBiometrics(
                                                activity = activity,
                                                cipher = cipher,
                                                onSuccess = { authCipher ->
                                                    val blob = BiometricCrypto.encrypt(authCipher)
                                                    viewModel.enableBiometricUnlock(
                                                        Base64.getEncoder().encodeToString(blob)
                                                    ) { ok ->
                                                        if (!ok) error = "Could not save biometric unlock."
                                                    }
                                                },
                                                onError = { error = it },
                                            )
                                        }
                                    }
                                }
                            },
                            enabled = biometricAvailable || biometricUnlockEnabled,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = { changingPin = true }) { Text("Change PIN") }
                    OutlinedButton(onClick = { addFiles.launch(arrayOf("video/*", "audio/*")) }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                    }
                    if (privateTracks.isNotEmpty()) {
                        OutlinedButton(onClick = { unhide(privateTracks) }) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Unhide all")
                        }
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
                            Text("Move ${tracksToStore.size} file${if (tracksToStore.size == 1) "" else "s"} into Private")
                    }
                }
                if (privateTracks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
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
                            Text("Nothing hidden yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "In Videos or Music, tap the ⋮ button on any item and choose \"Move to private\".",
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
    BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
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
    cipher: Cipher,
    onSuccess: (Cipher) -> Unit,
    onError: (String) -> Unit,
) {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val authCipher = result.cryptoObject?.cipher
                if (authCipher == null) {
                    onError("Biometric authentication was not verified. Use your PIN.")
                    return
                }
                runCatching { onSuccess(authCipher) }
                    .onFailure { onError("Biometric verification failed. Use your PIN.") }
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
        .setSubtitle("Use your enrolled fingerprint")
        .setNegativeButtonText("Use PIN")
        // CryptoObject requires Class 3 (Strong) biometrics; weak face unlock cannot bind a key.
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    runCatching {
        prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
    }.onFailure {
        onError("Strong biometric unlock is unavailable. Use your PIN.")
    }
}

@Composable
private fun PinCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.primary,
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
