package com.justtrack.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justtrack.app.data.local.AppThemeStyle
import com.justtrack.app.data.local.ThemeAppearanceMode
import com.justtrack.app.ui.TrackerViewModel
import com.justtrack.app.ui.theme.JustTrackTheme
import com.justtrack.app.widget.JustTrackWidgetUpdater

class MainActivity : FragmentActivity() {
    private val viewModel: TrackerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep reminder / renewal alarms armed (they're lost on force-stop and some OEM task killers).
        runCatching {
            com.justtrack.app.notifications.ReminderScheduler.sync(
                applicationContext,
                com.justtrack.app.data.local.AppPreferences(applicationContext).state.value,
            )
        }
        viewModel.handleLaunchIntent(intent)
        runCatching { publishShareTargets() }
        runCatching { com.justtrack.app.notifications.DailyChecks.schedule(applicationContext) }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val prefs = uiState.preferences
            val systemDark = isSystemInDarkTheme()
            val useDark = when {
                prefs.themeStyle == AppThemeStyle.AMOLED_BLACK &&
                    prefs.appearanceMode == ThemeAppearanceMode.SYSTEM -> true
                prefs.appearanceMode == ThemeAppearanceMode.DARK -> true
                prefs.appearanceMode == ThemeAppearanceMode.LIGHT -> false
                else -> systemDark
            }

            var unlocked by rememberSaveable { mutableStateOf(!prefs.biometricLockEnabled) }
            var authError by rememberSaveable { mutableStateOf<String?>(null) }

            val triggerBiometric: () -> Unit = {
                val manager = BiometricManager.from(this)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    if (manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS) {
                        val executor = ContextCompat.getMainExecutor(this)
                        val prompt = BiometricPrompt(
                            this,
                            executor,
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    unlocked = true
                                    authError = null
                                }

                                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                    authError = errString.toString()
                                }
                            },
                        )
                        val info = BiometricPrompt.PromptInfo.Builder()
                            .setTitle("Unlock just.track")
                            .setSubtitle("Verify your identity to open your tracker")
                            .setAllowedAuthenticators(authenticators)
                            .build()
                        prompt.authenticate(info)
                    } else {
                        unlocked = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    if (manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS) {
                        val executor = ContextCompat.getMainExecutor(this)
                        val prompt = BiometricPrompt(
                            this,
                            executor,
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    unlocked = true
                                    authError = null
                                }

                                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                    authError = errString.toString()
                                }
                            },
                        )
                        @Suppress("DEPRECATION")
                        val info = BiometricPrompt.PromptInfo.Builder()
                            .setTitle("Unlock just.track")
                            .setSubtitle("Verify your identity to open your tracker")
                            .setDeviceCredentialAllowed(true)
                            .build()
                        prompt.authenticate(info)
                    } else {
                        unlocked = true
                    }
                }
            }

            LaunchedEffect(prefs.biometricLockEnabled) {
                if (prefs.biometricLockEnabled && !unlocked) {
                    triggerBiometric()
                } else if (!prefs.biometricLockEnabled) {
                    unlocked = true
                }
            }

            DisposableEffect(useDark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { useDark },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { useDark },
                )
                onDispose {}
            }

            JustTrackTheme(
                themeStyle = prefs.themeStyle,
                appearanceMode = prefs.appearanceMode,
                animationsEnabled = prefs.animationsEnabled,
                hapticsEnabled = prefs.hapticsEnabled,
                privacyBlurEnabled = prefs.privacyBlurEnabled,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    if (prefs.biometricLockEnabled && !unlocked) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                            ) {
                                Icon(
                                    Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp),
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "just.track",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = authError ?: "Locked for privacy",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(24.dp))
                            Button(
                                onClick = triggerBiometric,
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Unlock")
                            }
                        }
                    } else {
                        MainNavigation(viewModel = viewModel)
                    }
                }
            }
        }
    }

    /** Puts "Saved chats" and "Wishlist" in the top row of the system share sheet. */
    private fun publishShareTargets() {
        val chats = androidx.core.content.pm.ShortcutInfoCompat.Builder(this, CHAT_SHARE_SHORTCUT)
            .setShortLabel("Saved chats")
            .setLongLabel("Save this chat")
            .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("justtrack://chats"), this, MainActivity::class.java))
            .setCategories(setOf("com.justtrack.app.category.CHAT"))
            .setLongLived(true)
            .build()
        androidx.core.content.pm.ShortcutManagerCompat.pushDynamicShortcut(this, chats)
        val shortcut = androidx.core.content.pm.ShortcutInfoCompat.Builder(this, "wishlist_share")
            .setShortLabel("Wishlist")
            .setLongLabel("Add to wishlist")
            .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("justtrack://wishlist"), this, MainActivity::class.java))
            .setCategories(setOf("com.justtrack.app.category.WISHLIST"))
            .setLongLived(true)
            .build()
        androidx.core.content.pm.ShortcutManagerCompat.pushDynamicShortcut(this, shortcut)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleLaunchIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        JustTrackWidgetUpdater.refreshAllAsync(applicationContext)
    }
}

/** Share-sheet entry that always saves to Saved chats, even for links from an AI app we don't know. */
const val CHAT_SHARE_SHORTCUT = "chat_share"
