package com.justtrack.app.domain

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The few cryptographic steps a backup needs. Android uses javax.crypto; the iPhone app hands in
 * one built on CryptoKit and CommonCrypto. Every value crosses as Base64 text so it passes
 * cleanly between Kotlin and Swift.
 */
interface BackupCipher {
    fun randomBase64(byteCount: Int): String

    /** PBKDF2 with HMAC-SHA256, giving [keyBytes] bytes. */
    fun deriveKeyBase64(password: String, saltBase64: String, iterations: Int, keyBytes: Int): String

    /** AES-GCM with a 128-bit tag; the result is the ciphertext followed by the tag. */
    fun sealBase64(keyBase64: String, ivBase64: String, plainText: String): String

    /** Null when the tag doesn't match: a wrong password or a changed file. */
    fun openBase64(keyBase64: String, ivBase64: String, sealedBase64: String): String?
}

internal expect fun platformBackupCipher(): BackupCipher?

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
    private const val KEY_BYTES = 32
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12

    /** At least this many characters; shorter passwords are too easy to guess offline. */
    const val MIN_PASSWORD_LENGTH = 6

    class WrongPasswordException : Exception("Wrong password, or the file was changed")

    /** Set by the iPhone app at launch; Android has one built in. */
    var cipher: BackupCipher? = platformBackupCipher()

    private fun requireCipher(): BackupCipher =
        cipher ?: throw IllegalStateException("Backup encryption isn't set up on this device")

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

    fun encrypt(plainText: String, password: String): String = encrypt(plainText, password, ITERATIONS)

    fun encrypt(plainText: String, password: String, iterations: Int): String {
        require(password.length >= MIN_PASSWORD_LENGTH) { "Password is too short" }
        val c = requireCipher()
        val salt = c.randomBase64(SALT_BYTES)
        val iv = c.randomBase64(IV_BYTES)
        val key = c.deriveKeyBase64(password, salt, iterations, KEY_BYTES)
        val sealed = c.sealBase64(key, iv, plainText)
        return json.encodeToString(
            Envelope.serializer(),
            Envelope(
                format = FORMAT,
                version = VERSION,
                kdf = "PBKDF2WithHmacSHA256",
                iterations = iterations,
                salt = salt,
                iv = iv,
                data = sealed,
            ),
        )
    }

    /** True when [text] is a password-protected backup rather than a plain one. */
    fun isEncrypted(text: String): Boolean {
        val head = text.trimStart().take(400)
        return head.startsWith("{") && head.contains("\"format\"") && head.contains(FORMAT)
    }

    /** @throws WrongPasswordException when the password is wrong or the file was altered. */
    @OptIn(ExperimentalEncodingApi::class)
    fun decrypt(text: String, password: String): String {
        val envelope = runCatching { json.decodeFromString(Envelope.serializer(), text) }
            .getOrElse { throw IllegalArgumentException("This isn't a just.track backup") }
        require(envelope.format == FORMAT) { "This isn't a just.track backup" }
        require(envelope.version <= VERSION) { "This backup needs a newer version of just.track" }
        // Reject damaged Base64 before it reaches the platform code.
        runCatching {
            Base64.decode(envelope.salt)
            Base64.decode(envelope.iv)
            Base64.decode(envelope.data)
        }.getOrElse { throw WrongPasswordException() }
        val c = requireCipher()
        val key = c.deriveKeyBase64(password, envelope.salt, envelope.iterations, KEY_BYTES)
        return c.openBase64(key, envelope.iv, envelope.data) ?: throw WrongPasswordException()
    }
}
