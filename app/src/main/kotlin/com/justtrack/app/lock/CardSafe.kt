package com.justtrack.app.lock

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.domain.CardSecrets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource

/**
 * Card numbers, kept apart from everything else the app saves. They're locked with one half of a key pair. The other
 * half never leaves the phone's secure hardware, which only uses it right after a fingerprint or the phone's own lock.
 * So they can't be opened by this app alone, or from a copy of its files. They aren't in backups either.
 */
class CardSafe(context: Context, private val box: Box = phoneBox) {
    interface Box {
        /** False when the phone has no screen lock, because then there'd be nothing guarding what's inside. */
        fun canLock(context: Context): Boolean
        fun lock(data: ByteArray): ByteArray
        fun unlock(activity: FragmentActivity, data: ByteArray, onError: (String) -> Unit, onDone: (ByteArray) -> Unit)
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // When it was added tells cards apart even after a restore, where the database's own numbers can be reused.
    private fun key(card: CardEntity) = "card_${card.createdAtMillis}"

    fun canLock(): Boolean = box.canLock(appContext)

    /** Enough to tell which card it is. */
    fun lastFour(card: CardEntity): String? = prefs.getString(key(card), null)?.substringBefore(':')

    /** False when the phone couldn't lock it away, and then nothing is kept. */
    fun put(card: CardEntity, secrets: CardSecrets): Boolean {
        if (!canLock()) return false
        val locked = runCatching { box.lock(secrets.encode().encodeToByteArray()) }.getOrNull() ?: return false
        return prefs.edit().putString(key(card), secrets.lastFour + ":" + Base64.encodeToString(locked, Base64.NO_WRAP)).commit()
    }

    fun remove(card: CardEntity) {
        prefs.edit().remove(key(card)).commit()
    }

    fun open(activity: FragmentActivity, card: CardEntity, onError: (String) -> Unit, onDone: (CardSecrets) -> Unit) {
        val locked = prefs.getString(key(card), null)?.substringAfter(':') ?: return onError(GONE)
        box.unlock(activity, Base64.decode(locked, Base64.NO_WRAP), onError) { data ->
            CardSecrets.decode(data.decodeToString())?.let(onDone) ?: onError(GONE)
        }
    }

    companion object {
        const val PREFS = "just_track_card_safe"
        internal const val GONE = "This can't be opened any more. Remove it and add it again."

        /** Tests swap this, because they have no secure hardware. */
        internal var phoneBox: Box = PhoneBox
    }
}

private object PhoneBox : CardSafe.Box {
    private const val ALIAS = "just_track_card_safe"
    private const val STORE = "AndroidKeyStore"
    private const val WAY = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
    private val padding = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA1, PSource.PSpecified.DEFAULT)

    /** Every use needs its own fingerprint or PIN. Before Android 11 the phone can only say "in the last few seconds". */
    private val everyUse = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    private fun store() = KeyStore.getInstance(STORE).apply { load(null) }

    override fun canLock(context: Context) = (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure == true

    override fun lock(data: ByteArray): ByteArray {
        // A new fingerprint (or a removed screen lock) makes Android retire the key for good. Locking new
        // details under it would make them unopenable too, so a dead key is replaced first.
        if (retired()) runCatching { store().deleteEntry(ALIAS) }
        val kept = store().getCertificate(ALIAS)?.publicKey ?: make()
        // Outside the secure hardware, or it would ask for a fingerprint just to lock something away.
        val open = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(kept.encoded))
        return Cipher.getInstance(WAY).apply { init(Cipher.ENCRYPT_MODE, open, padding) }.doFinal(data)
    }

    private fun make() = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, STORE).apply {
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA1)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .setUserAuthenticationRequired(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            spec.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            spec.setUserAuthenticationValidityDurationSeconds(10)
        }
        initialize(spec.build())
    }.generateKeyPair().public

    /** The key exists but Android has retired it: opening it can never work again. */
    private fun retired(): Boolean {
        val key = runCatching { store().getKey(ALIAS, null) as? PrivateKey }.getOrNull() ?: return false
        return try {
            Cipher.getInstance(WAY).init(Cipher.DECRYPT_MODE, key, padding)
            false
        } catch (_: android.security.keystore.KeyPermanentlyInvalidatedException) {
            true
        } catch (_: Exception) {
            false // Needs a fingerprint first, or the phone can't say: not retired.
        }
    }

    private fun cipher(): Cipher? = runCatching {
        val key = store().getKey(ALIAS, null) as PrivateKey
        Cipher.getInstance(WAY).apply { init(Cipher.DECRYPT_MODE, key, padding) }
    }.getOrNull()

    override fun unlock(activity: FragmentActivity, data: ByteArray, onError: (String) -> Unit, onDone: (ByteArray) -> Unit) {
        if (!canLock(activity)) return onError("Turn your phone's screen lock back on first.")
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("Show card details").setSubtitle("Use your fingerprint or the phone's lock")
        if (everyUse) {
            val ready = cipher() ?: return onError(CardSafe.GONE)
            info.setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            prompt(activity, onError) { result ->
                val opened = runCatching { result.cryptoObject!!.cipher!!.doFinal(data) }.getOrNull()
                if (opened != null) onDone(opened) else onError(CardSafe.GONE)
            }.authenticate(info.build(), BiometricPrompt.CryptoObject(ready))
        } else {
            @Suppress("DEPRECATION")
            info.setDeviceCredentialAllowed(true)
            prompt(activity, onError) {
                val opened = runCatching { cipher()!!.doFinal(data) }.getOrNull()
                if (opened != null) onDone(opened) else onError(CardSafe.GONE)
            }.authenticate(info.build())
        }
    }
}
