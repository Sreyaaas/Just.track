package com.justtrack.app

import com.justtrack.app.data.local.JustTrackDatabase
import org.junit.rules.ExternalResource

/** Each test gets its own database; the app keeps one open for as long as the process lives. */
class FreshDatabase : ExternalResource() {
    override fun before() = reset()
    override fun after() = reset()

    private fun reset() {
        val field = Class.forName("com.justtrack.app.data.local.JustTrackDatabaseBuilderKt").getDeclaredField("instance")
        field.isAccessible = true
        runCatching { (field.get(null) as JustTrackDatabase?)?.close() }
        field.set(null, null)
    }
}
