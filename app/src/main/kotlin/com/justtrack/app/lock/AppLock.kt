package com.justtrack.app.lock

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether the app has been unlocked. Kept in memory only, so a fresh start is always locked. */
internal object AppLock {
    var isOpen by mutableStateOf(false)
        private set
    private var leftAt: Long? = null

    fun open() {
        isOpen = true
        leftAt = null
    }

    fun lock() {
        isOpen = false
        leftAt = null
    }

    fun left(now: Long = SystemClock.elapsedRealtime()) {
        if (isOpen) leftAt = now
    }

    fun cameBack(awayMillis: Long, now: Long = SystemClock.elapsedRealtime()) {
        val left = leftAt ?: return
        if (now - left >= awayMillis) lock()
        leftAt = null
    }
}
