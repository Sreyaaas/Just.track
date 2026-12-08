package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCryptoTest {

    private val backup = """{"version":5,"accounts":[{"name":"Cash ₹"}],"transactions":[]}"""

    // Few iterations keep the test fast; the format records the count, so decrypt still works.
    private fun seal(text: String = backup, password: String = "goa-2027") =
        BackupCrypto.encrypt(text, password, iterations = 1_000)

    @Test
    fun `round trips with the right password`() {
        assertEquals(backup, BackupCrypto.decrypt(seal(), "goa-2027"))
    }

    @Test
    fun `contents are unreadable without the password`() {
        val sealed = seal()
        assertFalse(sealed.contains("Cash"))
        assertFalse(sealed.contains("accounts"))
    }

    @Test
    fun `same data encrypts differently each time`() {
        assertNotEquals(seal(), seal())
    }

    @Test(expected = BackupCrypto.WrongPasswordException::class)
    fun `wrong password is rejected`() {
        BackupCrypto.decrypt(seal(), "goa-2028")
    }

    @Test
    fun `a changed file is rejected`() {
        val sealed = seal()
        val dataStart = sealed.indexOf("\"data\"") + 10
        val flipped = sealed[dataStart].let { if (it == 'A') 'B' else 'A' }
        val tampered = sealed.substring(0, dataStart) + flipped + sealed.substring(dataStart + 1)
        try {
            BackupCrypto.decrypt(tampered, "goa-2027")
            fail("tampered file was accepted")
        } catch (_: BackupCrypto.WrongPasswordException) {
        }
    }

    @Test
    fun `tells encrypted and plain backups apart`() {
        assertTrue(BackupCrypto.isEncrypted(seal()))
        assertFalse(BackupCrypto.isEncrypted(backup))
        assertFalse(BackupCrypto.isEncrypted("not json"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `refuses very short passwords`() {
        BackupCrypto.encrypt(backup, "12345")
    }
}
