package br.com.porteirointeligente.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class BiometricHelperTest {

    @Test
    fun `verifyAuthenticatedCipher rejects null cipher`() {
        assertFalse(BiometricHelper.verifyAuthenticatedCipher(null))
    }

    @Test
    fun `verifyAuthenticatedCipher rejects uninitialized cipher`() {
        val uninitializedCipher = Cipher.getInstance("AES/GCM/NoPadding")
        assertFalse(BiometricHelper.verifyAuthenticatedCipher(uninitializedCipher))
    }

    @Test
    fun `verifyAuthenticatedCipher accepts authenticated AES-GCM cipher`() {
        val keyBytes = ByteArray(32).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"))
        }
        assertTrue(BiometricHelper.verifyAuthenticatedCipher(cipher))
    }
}
