package com.justtrack.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justtrack.app.data.local.AppThemeStyle
import com.justtrack.app.data.local.ThemeAppearanceMode
import com.justtrack.app.lock.AppLock
import com.justtrack.app.lock.LockCode
import com.justtrack.app.lock.LockScreen
import com.justtrack.app.ui.TrackerViewModel
import com.justtrack.app.ui.theme.JustTrackTheme
import com.justtrack.app.widget.JustTrackWidgetUpdater

class MainActivity : FragmentActivity() {
    private val viewModel: TrackerViewModel by viewModels()
    private val sections: com.justtrack.app.ui.sections.SectionsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep reminder / renewal alarms armed (they're lost on force-stop and some OEM task killers).
        runCatching {
            com.justtrack.app.notifications.ReminderScheduler.sync(
                applicationContext,
                com.justtrack.app.data.local.AppPreferences(applicationContext).state.value,
            )
        }
        viewModel.handleLaunchIntent(intent, sharedFrom = referrer?.host)
        runCatching { ShareTargets.publish(applicationContext) }
        JustTrackWidgetUpdater.refreshAllAsync(applicationContext)
        runCatching { com.justtrack.app.notifications.DailyChecks.schedule(applicationContext) }

        setContent {
            // The app is in English only, so it reads left to right on Arabic, Hebrew and Urdu phones too.
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
            ) {
                AppContent()
            }
        }
    }

    @Composable
    private fun AppContent() {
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

        val locked = prefs.biometricLockEnabled && !AppLock.isOpen
        // Brings the screen you were on back after unlocking.
        val screens = rememberSaveableStateHolder()
        LaunchedEffect(prefs.biometricLockEnabled) {
            // Keeps amounts out of the recent apps list, while your own screenshots still work.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!prefs.biometricLockEnabled)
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
                var picking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(viewModel.needsFeaturePick()) }
                if (picking) {
                    com.justtrack.app.ui.start.FeaturePicker(startingOn = viewModel.coreFeatures()) { on ->
                        viewModel.pickFeatures(on)
                        picking = false
                    }
                } else if (locked) {
                    LockScreen()
                } else {
                    screens.SaveableStateProvider("app") { MainNavigation(viewModel = viewModel, sections = sections) }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppLock.cameBack(LockCode(this).awayMillis)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleLaunchIntent(intent, sharedFrom = referrer?.host)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppLock.left()
        JustTrackWidgetUpdater.refreshAllAsync(applicationContext)
    }
}
