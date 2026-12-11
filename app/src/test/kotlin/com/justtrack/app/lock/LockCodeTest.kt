package com.justtrack.app.lock

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@RunWith(RobolectricTestRunner::class)
class LockCodeTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private var now = 1_000_000L

    private class FakeSigner : LockCode.Signer {
        var key: ByteArray? = ByteArray(32) { it.toByte() }
        override fun sign(data: ByteArray): ByteArray = signAgain(data)!!
        override fun signAgain(data: ByteArray): ByteArray? = key?.let { k -> Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(k, "HmacSHA256")) }.doFinal(data) }
        override fun forget() = Unit
    }

    private val signer = FakeSigner()
    private fun code() = LockCode(app, signer, { now }, rounds = 1_000)

    @Test
    fun `only the right code opens it, and the code isn't saved`() {
        code().set(CodeKind.PIN, "482913")
        assertEquals(CodeKind.PIN, code().kind)
        assertEquals(LockCode.Answer.WRONG, code().check("482914"))
        assertEquals(LockCode.Answer.WRONG, code().check(""))
        assertEquals(LockCode.Answer.RIGHT, code().check("482913"))
        val saved = app.getSharedPreferences(LockCode.PREFS, Context.MODE_PRIVATE).all
        assertFalse("482913" in saved.toString())
        code().clear()
        assertNull(code().kind)
    }

    @Test
    fun `guessing gets slower, and nothing skips the wait`() {
        code().set(CodeKind.PIN, "482913")
        repeat(5) { assertEquals(LockCode.Answer.WRONG, code().check("000000")) }
        assertEquals(LockCode.Answer.WAIT, code().check("482913"))
        assertEquals(30_000L, code().waitMillis())
        now += 29_000
        assertEquals(LockCode.Answer.WAIT, code().check("482913"))
        now = 5_000L // the phone restarted
        assertEquals(30_000L, code().waitMillis())
        now += 30_000
        assertEquals(LockCode.Answer.WRONG, code().check("000000"))
        assertEquals(60_000L, code().waitMillis())
        now += 60_000
        assertEquals(LockCode.Answer.RIGHT, code().check("482913"))
        assertEquals(0L, code().waitMillis())
        assertEquals(3_600_000L, LockCode.waitAfter(500))
    }

    @Test
    fun `without this phone's key the right code is no use`() {
        code().set(CodeKind.PASSWORD, "chai and rain")
        signer.key = null
        assertEquals(LockCode.Answer.BROKEN, code().check("chai and rain"))
    }

    @Test
    fun `easy codes are turned away`() {
        listOf("12345", "123456", "987654", "111111", "121212", "12a456").forEach { assertNotNull(it, LockCode.problemWith(CodeKind.PIN, it)) }
        listOf("short", "aaaaaaaa", "password").forEach { assertNotNull(it, LockCode.problemWith(CodeKind.PASSWORD, it)) }
        assertNull(LockCode.problemWith(CodeKind.PIN, "482913"))
        assertNull(LockCode.problemWith(CodeKind.PASSWORD, "chai and rain"))
    }

    @Test
    fun `locks again after you've been away`() {
        AppLock.open()
        AppLock.left(now = 0)
        AppLock.cameBack(60_000, now = 59_000)
        assertTrue(AppLock.isOpen)
        AppLock.left(now = 0)
        AppLock.cameBack(60_000, now = 60_000)
        assertFalse(AppLock.isOpen)
        AppLock.cameBack(0, now = 99_000)
        assertFalse(AppLock.isOpen)
    }
}
