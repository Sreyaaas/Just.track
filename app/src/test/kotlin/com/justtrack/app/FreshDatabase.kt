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
        (field.get(null) as JustTrackDatabase?)?.let(leaving::addLast)
        while (leaving.size > KEPT_OPEN) runCatching { leaving.removeFirst().close() }
        field.set(null, null)

        val application = ViewModelProvider.AndroidViewModelFactory::class.java.declaredFields
            .single { it.type == ViewModelProvider.AndroidViewModelFactory::class.java }
        application.isAccessible = true
        application.set(null, null)
    }

    private companion object {
        /**
         * A test can end while the app it opened is still starting. Closing the database under it throws in the
         * background, and the next test gets the blame, so each one closes a few tests later.
         */
        const val KEPT_OPEN = 4
        val leaving = ArrayDeque<JustTrackDatabase>()
    }
}
