package com.justtrack.app.domain

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal actual fun platformBackupCipher(): BackupCipher? = JcaBackupCipher

/** [BackupCipher] on javax.crypto, as Android has always used. */
object JcaBackupCipher : BackupCipher {
    private const val TAG_BITS = 128
    private val random = SecureRandom()
    private val encoder = Base64.getEncoder()
    private val decoder = Base64.getDecoder()

    override fun randomBase64(byteCount: Int): String =
        encoder.encodeToString(ByteArray(byteCount).also(random::nextBytes))

    override fun deriveKeyBase64(password: String, saltBase64: String, iterations: Int, keyBytes: Int): String {
        val spec = PBEKeySpec(password.toCharArray(), decoder.decode(saltBase64), iterations, keyBytes * 8)
        try {
            return encoder.encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
        } finally {
            spec.clearPassword()
        }
    }

    override fun sealBase64(keyBase64: String, ivBase64: String, plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(keyBase64), GCMParameterSpec(TAG_BITS, decoder.decode(ivBase64)))
        return encoder.encodeToString(cipher.doFinal(plainText.toByteArray(Charsets.UTF_8)))
    }

    override fun openBase64(keyBase64: String, ivBase64: String, sealedBase64: String): String? {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(keyBase64), GCMParameterSpec(TAG_BITS, decoder.decode(ivBase64)))
        return try {
            cipher.doFinal(decoder.decode(sealedBase64)).toString(Charsets.UTF_8)
        } catch (_: AEADBadTagException) {
            null
        }
    }

    private fun key(keyBase64: String) = SecretKeySpec(decoder.decode(keyBase64), "AES")
}
