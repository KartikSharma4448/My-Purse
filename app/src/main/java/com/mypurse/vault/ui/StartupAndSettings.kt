package com.mypurse.vault.ui

import android.app.KeyguardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.mypurse.vault.BuildConfig
import com.mypurse.vault.data.readableSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.vaultSettings by preferencesDataStore("settings")

internal fun localVaultConsentAcceptedOrDefault(accepted: Boolean?): Boolean = accepted ?: false

class VaultPreferences(context: Context) {
    private val data = context.applicationContext.vaultSettings
    private val lockKey = booleanPreferencesKey("app_lock")
    private val localVaultConsentKey = booleanPreferencesKey("local_vault_consent_accepted")
    val lockEnabled: Flow<Boolean> = data.data.map { it[lockKey] ?: false }
    val localVaultConsentAccepted: Flow<Boolean?> =
        data.data.map { localVaultConsentAcceptedOrDefault(it[localVaultConsentKey]) }

    suspend fun setLock(value: Boolean) {
        data.edit { it[lockKey] = value }
    }

    suspend fun setLocalVaultConsentAccepted() {
        data.edit { it[localVaultConsentKey] = true }
    }
}

@Composable
fun LocalVaultConsentScreen(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    var agreed by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.primaryContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Text(
                text = "Before you use My Purse",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onBackground,
                textAlign = TextAlign.Center
            )

            Surface(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Your vault stays on this device",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = "If you choose to add card details, ID images or documents, My Purse stores them in an encrypted vault on this device. The app developer does not receive or store your vault contents on a server.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = "Sharing or copying information is optional and can make the selected content available to another app. Clearing My Purse app data or uninstalling it permanently deletes your local vault. Keep original copies of important documents.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .toggleable(
                        value = agreed,
                        role = Role.Checkbox,
                        onValueChange = { agreed = it }
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = agreed,
                    onCheckedChange = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "I understand and agree to My Purse storing the information I choose in an encrypted vault on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface
                )
            }

            Button(
                onClick = onAccept,
                enabled = agreed,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text("Agree and continue")
            }

            TextButton(
                onClick = onDecline,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Decline and exit")
            }

            PrivacyPolicyButton()
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun IntroVideo(onDone: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val finish by rememberUpdatedState(onDone)
    val completed = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val triggerDone = remember {
        {
            if (completed.compareAndSet(false, true)) {
                finish()
            }
        }
    }
    val backgroundColor = MaterialTheme.colorScheme.background
    val shutterArgb = backgroundColor.toArgb()

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            setMediaItem(MediaItem.fromUri(Uri.parse("asset:///loading-animation.mp4")))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player, owner) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) triggerDone()
            }

            override fun onPlayerError(error: PlaybackException) {
                triggerDone()
            }
        }
        player.addListener(listener)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> player.pause()
                Lifecycle.Event.ON_START -> player.play()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(Unit) {
        delay(15_000)
        triggerDone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(shutterArgb)
                }
            },
            update = { view ->
                view.setShutterBackgroundColor(shutterArgb)
            },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color(0x7A101526),
                            0.34f to Color.Transparent,
                            0.58f to Color(0x33101526),
                            1f to Color(0xE6101526)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.padding(12.dp).size(24.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "MY PURSE",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "YOUR PRIVATE VAULT",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.76f)
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = Color(0xE6101526),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Everything important,\none private place.",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = "Your cards and documents, securely stored on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.76f)
                    )
                }
            }
        }
    }
}

@Composable
fun LockOnBackground(
    enabled: Boolean,
    suppressLock: Boolean,
    onClearSuppress: () -> Unit,
    onLock: () -> Unit
) {
    val owner = LocalLifecycleOwner.current
    val currentEnabled by rememberUpdatedState(enabled)
    val currentSuppress by rememberUpdatedState(suppressLock)
    val currentClearSuppress by rememberUpdatedState(onClearSuppress)
    val currentOnLock by rememberUpdatedState(onLock)

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (currentSuppress) {
                    currentClearSuppress()
                } else if (currentEnabled) {
                    currentOnLock()
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

private fun deviceAuthAvailabilityError(context: Context): String? {
    val biometricManager = BiometricManager.from(context)
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
            val auth = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            when (biometricManager.canAuthenticate(auth)) {
                BiometricManager.BIOMETRIC_SUCCESS -> null
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    "Set up a screen lock or biometric in Android settings first."
                else -> "Device authentication is unavailable on this device."
            }
        }

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (keyguard?.isDeviceSecure == true) {
                null
            } else if (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) {
                null
            } else {
                "Set up a screen lock or biometric in Android settings first."
            }
        }

        else -> {
            when (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)) {
                BiometricManager.BIOMETRIC_SUCCESS -> null
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    "Enroll a fingerprint or biometric in Android settings first."
                else -> "Biometric authentication is unavailable on this device."
            }
        }
    }
}

fun authenticate(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val availabilityError = deviceAuthAvailabilityError(activity)
    if (availabilityError != null) {
        onError(availabilityError)
        return
    }

    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(code: Int, message: CharSequence) {
                val cleanMessage = when (code) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED -> "Authentication cancelled."
                    BiometricPrompt.ERROR_NO_BIOMETRICS,
                    BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ->
                        "Set up a screen lock or biometric in Android settings first."
                    else -> message.toString().ifBlank { "Authentication failed. Try again." }
                }
                onError(cleanMessage)
            }
        }
    )

    val infoBuilder = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock My Purse")
        .setSubtitle("Verify your identity to open your local vault")

    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
            infoBuilder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        }

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
            val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (keyguard?.isDeviceSecure == true) {
                @Suppress("DEPRECATION")
                infoBuilder.setDeviceCredentialAllowed(true)
            } else {
                infoBuilder
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .setNegativeButtonText("Cancel")
            }
        }

        else -> {
            infoBuilder
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .setNegativeButtonText("Cancel")
        }
    }

    try {
        prompt.authenticate(infoBuilder.build())
    } catch (e: Exception) {
        onError(e.message ?: "Authentication is unavailable right now.")
    }
}

@Composable
fun UnlockScreen(activity: FragmentActivity, onUnlocked: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var error by remember { mutableStateOf<String?>(null) }
    val latestOnUnlocked by rememberUpdatedState(onUnlocked)

    LaunchedEffect(Unit) {
        authenticate(
            activity = activity,
            onSuccess = { latestOnUnlocked() },
            onError = { error = it }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.primaryContainer,
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked vault",
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Text(
                text = "My Purse",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground
            )
            Text(
                text = "Protected on this device",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    error = null
                    authenticate(
                        activity = activity,
                        onSuccess = { latestOnUnlocked() },
                        onError = { error = it }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Unlock")
            }
            error?.let { message ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onErrorContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    prefs: VaultPreferences,
    activity: FragmentActivity,
    bytes: Long,
    cards: Int,
    documents: Int,
    onBeforeAuth: () -> Unit = {},
    onAfterAuth: () -> Unit = {},
    onAuthenticated: () -> Unit,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val lockEnabled by prefs.lockEnabled.collectAsStateWithLifecycle(initialValue = null)
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.onSurface
    ) {
        SecureDialogWindow()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                ToolIcon(
                    icon = Icons.Rounded.Close,
                    label = "Close settings",
                    onClick = onClose
                )
            }

            SettingsSectionCard(title = "Security") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        tint = colors.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App lock",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Require biometric or device screen lock when opening",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = lockEnabled == true,
                        enabled = lockEnabled != null,
                        onCheckedChange = { targetEnabled ->
                            error = null
                            if (!targetEnabled) {
                                onBeforeAuth()
                                authenticate(
                                    activity = activity,
                                    onSuccess = {
                                        onAfterAuth()
                                        scope.launch { prefs.setLock(false) }
                                    },
                                    onError = {
                                        onAfterAuth()
                                        error = it
                                    }
                                )
                            } else {
                                val availabilityError = deviceAuthAvailabilityError(activity)
                                if (availabilityError != null) {
                                    error = availabilityError
                                } else {
                                    onBeforeAuth()
                                    authenticate(
                                        activity = activity,
                                        onSuccess = {
                                            onAfterAuth()
                                            onAuthenticated()
                                            scope.launch { prefs.setLock(true) }
                                        },
                                        onError = {
                                            onAfterAuth()
                                            error = it
                                        }
                                    )
                                }
                            }
                        }
                    )
                }

                error?.let { message ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = colors.secondary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Screenshot protection",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (!BuildConfig.DEBUG) {
                                "Active across vault screens and modals"
                            } else {
                                "Active in release builds (FLAG_SECURE)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            SettingsSectionCard(title = "Storage") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Encrypted vault size",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface
                    )
                    Text(
                        text = readableSize(bytes),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = colors.primary
                    )
                }
                Text(
                    text = "$cards cards · $documents documents",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = "Files stay encrypted on this device. Uninstalling My Purse or clearing app data deletes the vault. Keep original copies of important documents.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            SettingsSectionCard(title = "About") {
                PrivacyPolicyButton()
                Text(
                    text = "My Purse ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary
            )
            content()
        }
    }
}
