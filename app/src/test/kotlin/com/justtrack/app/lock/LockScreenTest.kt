package com.justtrack.app.lock

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.AppPreferences
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h892dp-xhdpi")
class LockScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val real = LockCode.phoneSigner

    @Before
    fun lock() {
        LockCode.phoneSigner = object : LockCode.Signer {
            override fun sign(data: ByteArray) = data
            override fun signAgain(data: ByteArray) = data
            override fun forget() = Unit
        }
        LockCode(app, rounds = 1_000).set(CodeKind.PIN, "482913")
        AppPreferences(app).setBiometricLockEnabled(true)
        AppLock.lock()
    }

    @After
    fun unlock() {
        LockCode.phoneSigner = real
        LockCode(app).clear()
        AppLock.lock()
    }

    private fun shown(text: String): Boolean {
        shadowOf(Looper.getMainLooper()).idle()
        return compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun type(pin: String) {
        pin.forEach { compose.onNodeWithText("$it").performClick() }
        compose.onNodeWithText("Unlock").performClick()
    }

    @Test
    fun `nothing shows until the PIN is right`() {
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { activity ->
            compose.waitUntil(20_000) { shown("Enter your PIN") }
            assertFalse(shown("records"))
            System.getenv("SCREENSHOT_DIR")?.let { dir ->
                "4829".forEach { compose.onNodeWithText("$it").performClick() }
                compose.waitForIdle()
                activity.onActivity {
                    val view = it.window.decorView
                    val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(image))
                    File(dir, "lock.png").outputStream().use { out -> image.compress(Bitmap.CompressFormat.PNG, 100, out) }
                }
                compose.onNodeWithText("Unlock").performClick()
                compose.waitUntil(20_000) { shown("That's not it") }
            }
            type("000000")
            compose.waitUntil(20_000) { shown("That's not it") }
            assertFalse(shown("records"))
            type("482913")
            compose.waitUntil(20_000) { shown("records") }
            assertTrue(AppLock.isOpen)

            // Coming back after a while asks again.
            LockCode(app).awayMillis = 0L
            activity.moveToState(Lifecycle.State.CREATED)
            activity.moveToState(Lifecycle.State.RESUMED)
            compose.waitUntil(20_000) { shown("Enter your PIN") }
            assertFalse(shown("records"))
        }
    }
}
