package com.ahadu.player

import com.ahadu.player.data.BackupCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupCryptoTest {
    @Test
    fun `a protected backup opens only with its password`() {
        val sealed = BackupCrypto.encrypt("secret data", "pass")
        assertEquals("secret data", BackupCrypto.decrypt(sealed, "pass"))
        assertNull(BackupCrypto.decrypt(sealed, "wrong"))
    }
}
