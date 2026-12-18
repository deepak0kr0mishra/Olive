package com.olive.diary.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import javax.crypto.AEADBadTagException

class BackupCryptoTest {
    @Test
    fun encryptAndDecrypt_roundTripsUtf8Content() {
        val secret = "Olive 2027 backup payload — café & notes"
        val encrypted = BackupCrypto.encrypt(secret, "passphrase-2027")
        val decrypted = BackupCrypto.decrypt(encrypted, "passphrase-2027")
        assertEquals(secret, decrypted)
    }

    @Test
    fun decrypt_withWrongPassphrase_throwsAuthError() {
        val encrypted = BackupCrypto.encrypt("sensitive diary", "correct-pass")
        assertThrows(AEADBadTagException::class.java) {
            BackupCrypto.decrypt(encrypted, "wrong-pass")
        }
    }
}
