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
    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(DemoMode.wrap(newBase))

    private val viewModel: TrackerViewModel by viewModels()
    private val sections: com.justtrack.app.ui.sections.SectionsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Show mode opens on its sample set, filled the first time before any screen reads it.
        if (DemoMode.isOn(this)) DemoSeed.ensure(applicationContext)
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
                // Not in the way of a share, a widget or a reminder: those go where they were going.
                var whatsNew by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(intent?.action == Intent.ACTION_MAIN && viewModel.needsWhatsNew()) }
                if (picking) {
                    var startWith by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(viewModel.coreFeatures()) }
                    var restored by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    val restore = com.justtrack.app.ui.settings.rememberBackupRestore(viewModel::decryptBackup, fresh = true) { content, backup ->
                        viewModel.restoreJsonBackup(content) { result ->
                            if (result.isFailure) {
                                com.justtrack.app.ui.settings.tell(this@MainActivity, "That backup couldn't be restored. Nothing was changed")
                            } else if (backup.extras?.settings?.containsKey("just_track_prefs") == true) {
                                viewModel.keepRestoredFeatures()
                                picking = false
                            } else {
                                // An older backup doesn't say which sections were on: tick the ones it has things in.
                                startWith = viewModel.coreFeatures() + com.justtrack.app.ui.settings.sectionsIn(backup)
                                restored = true
                                com.justtrack.app.ui.settings.tell(this@MainActivity, "Everything's back. Check the sections you want")
                            }
                        }
                    }
                    com.justtrack.app.ui.start.FeaturePicker(startWith, onRestore = restore.takeIf { !restored }) { on ->
                        viewModel.pickFeatures(on)
                        picking = false
                    }
                } else if (locked) {
                    LockScreen()
                } else if (whatsNew) {
                    com.justtrack.app.ui.start.WhatsNew(prefs, viewModel::setFeatureShown) { viewModel.sawWhatsNew(); whatsNew = false }
                } else {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        screens.SaveableStateProvider("app") { MainNavigation(viewModel = viewModel, sections = sections) }
                        if (DemoMode.isOn(this@MainActivity)) com.justtrack.app.ui.settings.ShowModePill(Modifier.align(androidx.compose.ui.Alignment.TopCenter))
                    }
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
