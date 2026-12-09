package com.justtrack.app.domain

/** The iPhone app sets [BackupCrypto.cipher] at launch with one written in Swift (CryptoKit). */
internal actual fun platformBackupCipher(): BackupCipher? = null
