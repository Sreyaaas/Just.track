package com.justtrack.app

import androidx.lifecycle.ViewModelProvider
import com.justtrack.app.data.local.JustTrackDatabase
import org.junit.rules.ExternalResource

/**
 * Each test gets its own database and settings. The app keeps one database open for as long as the process
 * lives, and AndroidX keeps the first Application it sees, so without this every test after the first one
 * would quietly run on the first one's data.
 */
class FreshDatabase : ExternalResource() {
    override fun before() = reset()
    override fun after() = reset()

    private fun reset() {
        val field = Class.forName("com.justtrack.app.data.local.JustTrackDatabaseBuilderKt").getDeclaredField("instance")
        field.isAccessible = true
        runCatching { (field.get(null) as JustTrackDatabase?)?.close() }
        field.set(null, null)

        val application = ViewModelProvider.AndroidViewModelFactory::class.java.declaredFields
            .single { it.type == ViewModelProvider.AndroidViewModelFactory::class.java }
        application.isAccessible = true
        application.set(null, null)
    }
}
