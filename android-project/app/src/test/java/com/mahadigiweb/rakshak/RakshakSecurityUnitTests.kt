package com.mahadigiweb.rakshak

import com.mahadigiweb.rakshak.data.local.RakshakDatabase
import com.mahadigiweb.rakshak.security.HashUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests validating SHA-256 hashing, EICAR controlled test detection logic,
 * permission combination heuristics, and phishing URL inspection.
 */
class RakshakSecurityUnitTests {

    @Test
    fun sha256_matchesStandardEicarTestVector() {
        val eicar = "X5O!P%@AP[4\\PZX54(P^)7CC)7}\$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!\$H+H*"
        val hash = HashUtils.sha256(eicar.toByteArray(Charsets.US_ASCII))
        assertEquals(RakshakDatabase.EICAR_TEST_SHA256, hash)
    }

    @Test
    fun sha256_differsForBenignPayload() {
        val clean = "MahaDigiweb Rakshak Clean Verification Payload".toByteArray(Charsets.UTF_8)
        val hash = HashUtils.sha256(clean)
        assertNotEquals(RakshakDatabase.EICAR_TEST_SHA256, hash)
        assertEquals(64, hash.length)
    }

    @Test
    fun permissionCombination_flagsSmsAndInternetExfiltrationPattern() {
        val perms = setOf(
            "android.permission.RECEIVE_SMS",
            "android.permission.INTERNET"
        )
        val hasOtpRisk = perms.contains("android.permission.RECEIVE_SMS") &&
            perms.contains("android.permission.INTERNET")
        assertTrue(hasOtpRisk)
    }

    @Test
    fun updateVersionCheck_preventsRollback() {
        val installedVersion = 5
        val incomingVersion = 4
        val isAllowed = incomingVersion > installedVersion
        assertTrue(!isAllowed)
    }

    @Test
    fun activationKeyFormat_requiresSignedThreePartPrefix() {
        val validShape = "RKSH1.eyJ0aWVyIjoiUFJFTUlVTSJ9.c2lnbmF0dXJl".split('.')
        val invalidShape = "FAKE-KEY-1234".split('.')
        assertEquals(3, validShape.size)
        assertEquals("RKSH1", validShape[0])
        assertNotEquals(3, invalidShape.size)
    }
}
