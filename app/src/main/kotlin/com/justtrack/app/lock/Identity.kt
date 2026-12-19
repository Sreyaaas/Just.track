package com.justtrack.app.lock

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

internal tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

internal fun prompt(activity: FragmentActivity, onError: (String) -> Unit, onDone: (BiometricPrompt.AuthenticationResult) -> Unit) = BiometricPrompt(
    activity,
    ContextCompat.getMainExecutor(activity),
    object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onDone(result)
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            val closed = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON || errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_CANCELED
            onError(if (closed) "" else errString.toString())
        }
    },
)

/** Asks for a fingerprint or the phone's own PIN, pattern or password. */
internal object PhoneLock {
    /**
     * A phone with no screen lock at all has nothing to ask for, so it goes ahead. Anything else that stops the
     * question, such as a busy fingerprint reader, is an error and keeps the app locked.
     */
    fun ask(activity: FragmentActivity, title: String, subtitle: String, onError: (String) -> Unit = {}, mustCheck: Boolean = false, onDone: () -> Unit) {
        val phoneIsLocked = (activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure ?: true
        // [mustCheck]: standing in for the app's own code, so a phone with nothing to check never just opens.
        if (!phoneIsLocked) return if (mustCheck) onError("Your just.track code can't be checked on this phone any more. Turn on a screen lock in the phone's settings, then unlock with it.") else onDone()
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            info.setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            info.setDeviceCredentialAllowed(true)
        }
        prompt(activity, onError) { onDone() }.authenticate(info.build())
    }
}

/**
 * A fingerprint in place of the app's own code. It's tied to a key that stops working when a new fingerprint is
 * added to the phone, so someone who knows the phone's PIN can't add theirs and walk in. The code turns it back on.
 */
internal object Fingerprint {
    private const val ALIAS = "just_track_fingerprint"
    private const val STORE = "AndroidKeyStore"

    fun isOnPhone(context: Context): Boolean = BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    /** Trusts the fingerprints that are on the phone right now. Only call this once the code has been entered. */
    fun trust(context: Context) {
        if (!isOnPhone(context) || cipher() != null) return
        runCatching {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply {
                init(
                    KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                        .setUserAuthenticationRequired(true)
                        .setInvalidatedByBiometricEnrollment(true)
                        .build(),
                )
            }.generateKey()
        }
    }

    fun forget() {
        runCatching { KeyStore.getInstance(STORE).apply { load(null) }.deleteEntry(ALIAS) }
    }

    /** Null when the fingerprints have changed since, or were never trusted. */
    private fun cipher(): Cipher? = runCatching {
        val key = KeyStore.getInstance(STORE).apply { load(null) }.getKey(ALIAS, null) as? SecretKey ?: return null
        Cipher.getInstance("AES/CBC/PKCS7Padding").apply { init(Cipher.ENCRYPT_MODE, key) }
    }.getOrNull()

    fun isReady(context: Context): Boolean = isOnPhone(context) && cipher() != null

    fun ask(activity: FragmentActivity, title: String, instead: String, onError: (String) -> Unit, onDone: () -> Unit) {
        val locked = cipher() ?: return onError("Your fingerprints changed. Enter your code to use them again.")
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setNegativeButtonText(instead)
            .build()
        prompt(activity, onError) { result ->
            // The key only works after a real fingerprint, so a faked "success" gets nowhere.
            val worked = runCatching { result.cryptoObject!!.cipher!!.doFinal(byteArrayOf(1)) }.isSuccess
            if (worked) onDone() else onError("That didn't work. Use your code.")
        }.authenticate(info, BiometricPrompt.CryptoObject(locked))
    }
}
