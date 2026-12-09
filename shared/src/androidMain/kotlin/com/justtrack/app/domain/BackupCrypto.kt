package com.justtrack.app.domain

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Password protection for backup files. The file stays JSON (so it keeps the .json name and the
 * same restore picker), but the data inside is AES-256-GCM encrypted with a key derived from the
 * password by PBKDF2. Without the password the contents can't be read, and any change to the file
 * is detected on restore.
 */
object BackupCrypto {

    const val FORMAT = "just.track encrypted backup"
    private const val VERSION = 1
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    /** At least this many characters; shorter passwords are too easy to guess offline. */
    const val MIN_PASSWORD_LENGTH = 6

    class WrongPasswordException : Exception("Wrong password, or the file was changed")

    @Serializable
    private data class Envelope(
        val format: String,
        val version: Int,
        val kdf: String,
        val iterations: Int,
        val salt: String,
        val iv: String,
        val data: String,
    )

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val random = SecureRandom()

    fun encrypt(plainText: String, password: String, iterations: Int = ITERATIONS): String {
        require(password.length >= MIN_PASSWORD_LENGTH) { "Password is too short" }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
        val sealed = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return json.encodeToString(
            Envelope.serializer(),
            Envelope(
                format = FORMAT,
                version = VERSION,
                kdf = "PBKDF2WithHmacSHA256",
                iterations = iterations,
                salt = b64.encodeToString(salt),
                iv = b64.encodeToString(iv),
                data = b64.encodeToString(sealed),
            ),
        )
    }

    /** True when [text] is a password-protected backup rather than a plain one. */
    fun isEncrypted(text: String): Boolean {
        val head = text.trimStart().take(400)
        return head.startsWith("{") && head.contains("\"format\"") && head.contains(FORMAT)
    }

    /** @throws WrongPasswordException when the password is wrong or the file was altered. */
    fun decrypt(text: String, password: String): String {
        val envelope = runCatching { json.decodeFromString(Envelope.serializer(), text) }
            .getOrElse { throw IllegalArgumentException("This isn't a just.track backup") }
        require(envelope.format == FORMAT) { "This isn't a just.track backup" }
        require(envelope.version <= VERSION) { "This backup needs a newer version of just.track" }
        val b64 = Base64.getDecoder()
        val salt = b64.decode(envelope.salt)
        val iv = b64.decode(envelope.iv)
        val sealed = b64.decode(envelope.data)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt, envelope.iterations), GCMParameterSpec(TAG_BITS, iv))
        val plain = try {
            cipher.doFinal(sealed)
        } catch (_: AEADBadTagException) {
            throw WrongPasswordException()
        }
        return plain.toString(Charsets.UTF_8)
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
