package com.justtrack.app.lock

import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.justtrack.app.domain.JcaBackupCipher
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

enum class CodeKind(val label: String) { PIN("PIN"), PASSWORD("password") }

/**
 * The app's own PIN or password. The code itself is never saved. What's kept is a slow hash of it, signed with a
 * key that can't leave this phone's secure hardware, so a copy of the app's files can't be used to guess it.
 * Wrong guesses cost more and more time, and neither closing the app, changing the clock nor restarting skips the wait.
 */
class LockCode(
    context: Context,
    private val signer: Signer = phoneSigner,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val rounds: Int = 210_000,
) {
    interface Signer {
        fun sign(data: ByteArray): ByteArray

        /** Null when the key is gone, as after moving to a new phone. */
        fun signAgain(data: ByteArray): ByteArray?
        fun forget()
    }

    enum class Answer { RIGHT, WRONG, WAIT, BROKEN }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val kind: CodeKind? get() = prefs.getString(KIND, null)?.let { saved -> CodeKind.entries.firstOrNull { it.name == saved } }

    /** Whether a fingerprint opens the app too. */
    var fingerprint: Boolean
        get() = prefs.getBoolean(FINGERPRINT, true)
        set(value) = prefs.edit().putBoolean(FINGERPRINT, value).apply()

    /** How long the app can be out of sight before it locks again. */
    var awayMillis: Long
        get() = prefs.getLong(AWAY, 60_000L)
        set(value) = prefs.edit().putLong(AWAY, value).apply()

    /** Slow on purpose: keep it off the main thread. */
    @Synchronized
    fun set(kind: CodeKind, code: String) {
        val salt = JcaBackupCipher.randomBase64(16)
        val signed = signer.sign(hash(code, salt, rounds))
        prefs.edit()
            .putString(KIND, kind.name).putString(SALT, salt).putInt(ROUNDS, rounds)
            .putString(SIGNED, Base64.encodeToString(signed, Base64.NO_WRAP))
            .remove(TRIES).remove(FAILED_AT)
            .commit()
    }

    @Synchronized
    fun clear() {
        prefs.edit().remove(KIND).remove(SALT).remove(ROUNDS).remove(SIGNED).remove(TRIES).remove(FAILED_AT).commit()
        signer.forget()
    }

    /** Slow on purpose: keep it off the main thread. */
    @Synchronized
    fun check(code: String): Answer {
        if (waitMillis() > 0L) return Answer.WAIT
        val salt = prefs.getString(SALT, null) ?: return Answer.BROKEN
        val kept = prefs.getString(SIGNED, null) ?: return Answer.BROKEN
        // Counted before it's checked, so closing the app halfway doesn't give a free guess.
        prefs.edit().putInt(TRIES, prefs.getInt(TRIES, 0) + 1).putLong(FAILED_AT, clock()).commit()
        val signed = signer.signAgain(hash(code, salt, prefs.getInt(ROUNDS, rounds))) ?: return Answer.BROKEN
        if (!MessageDigest.isEqual(signed, Base64.decode(kept, Base64.NO_WRAP))) return Answer.WRONG
        prefs.edit().remove(TRIES).remove(FAILED_AT).commit()
        return Answer.RIGHT
    }

    /** How long until the next guess is allowed. */
    @Synchronized
    fun waitMillis(): Long {
        val wait = waitAfter(prefs.getInt(TRIES, 0))
        if (wait == 0L) return 0L
        val now = clock()
        val failedAt = prefs.getLong(FAILED_AT, 0L).let { saved ->
            // The phone restarted, which sets this clock back to zero: wait again from the start.
            if (saved > now) now.also { prefs.edit().putLong(FAILED_AT, it).commit() } else saved
        }
        return (failedAt + wait - now).coerceAtLeast(0L)
    }

    private fun hash(code: String, salt: String, rounds: Int): ByteArray =
        JcaBackupCipher.deriveKeyBase64(code, salt, rounds, 32).encodeToByteArray()

    companion object {
        /** Tests swap this, because they have no secure hardware. */
        internal var phoneSigner: Signer = PhoneSigner

        const val PREFS = "just_track_app_lock"
        private const val KIND = "kind"
        private const val SALT = "salt"
        private const val ROUNDS = "rounds"
        private const val SIGNED = "signed"
        private const val TRIES = "tries"
        private const val FAILED_AT = "failed_at"
        private const val FINGERPRINT = "fingerprint"
        private const val AWAY = "away_millis"

        /** Five guesses, then 30 seconds, a minute, two, four, up to an hour. */
        fun waitAfter(tries: Int): Long = if (tries < 5) 0L else (30_000L shl (tries - 5).coerceAtMost(7)).coerceAtMost(3_600_000L)

        /** What's wrong with a new code, or null when it's fine. */
        fun problemWith(kind: CodeKind, code: String): String? = when (kind) {
            CodeKind.PIN -> when {
                code.any { it !in '0'..'9' } -> "Only numbers in a PIN"
                code.length < 6 -> "Use at least 6 numbers"
                code.toSet().size < 3 || code.zipWithNext().map { (a, b) -> b - a }.toSet().singleOrNull() in listOf(1, -1) -> "That one's too easy to guess"
                else -> null
            }
            CodeKind.PASSWORD -> when {
                code.length < 8 -> "Use at least 8 characters"
                code.toSet().size < 4 || code.lowercase() in listOf("password", "password1", "12345678", "123456789", "qwertyui", "justtrack") -> "That one's too easy to guess"
                else -> null
            }
        }
    }
}

/** Signs with a key made inside the phone's secure hardware, which never hands it out. */
private object PhoneSigner : LockCode.Signer {
    private const val ALIAS = "just_track_app_lock"
    private const val STORE = "AndroidKeyStore"

    private fun key(): SecretKey? = KeyStore.getInstance(STORE).apply { load(null) }.getKey(ALIAS, null) as? SecretKey

    private fun SecretKey.sign(data: ByteArray) = Mac.getInstance("HmacSHA256").apply { init(this@sign) }.doFinal(data)

    override fun sign(data: ByteArray): ByteArray {
        val key = key() ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, STORE).apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN).build())
        }.generateKey()
        return key.sign(data)
    }

    override fun signAgain(data: ByteArray): ByteArray? = key()?.sign(data)

    override fun forget() {
        runCatching { KeyStore.getInstance(STORE).apply { load(null) }.deleteEntry(ALIAS) }
    }
}
