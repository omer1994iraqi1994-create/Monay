package com.example

import com.example.data.model.CarrierType
import com.example.security.PasswordHasher
import com.example.security.RateLimiter
import com.example.security.SecurityValidators
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityAndValidatorsTest {

    @Test
    fun `password hashing produces unique salt and verifies correctly`() {
        val h1 = PasswordHasher.hashSecret("StrongPass1")
        val h2 = PasswordHasher.hashSecret("StrongPass1")

        assertNotEquals(h1.saltBase64, h2.saltBase64)
        assertNotEquals(h1.hashBase64, h2.hashBase64)
        assertNotEquals("StrongPass1", h1.hashBase64)
        assertTrue(PasswordHasher.verifySecret("StrongPass1", h1.hashBase64, h1.saltBase64))
        assertFalse(PasswordHasher.verifySecret("WrongPass1", h1.hashBase64, h1.saltBase64))
        assertFalse(PasswordHasher.verifySecret("", h1.hashBase64, h1.saltBase64))
    }

    @Test
    fun `password strength rejects weak passwords`() {
        assertNotNull(SecurityValidators.validatePasswordStrength("short1A"))
        assertNotNull(SecurityValidators.validatePasswordStrength("alllowercase1"))
        assertNotNull(SecurityValidators.validatePasswordStrength("ALLUPPERCASE1"))
        assertNotNull(SecurityValidators.validatePasswordStrength("NoDigitsHere"))
        assertNull(SecurityValidators.validatePasswordStrength("Baghdad2026!"))
    }

    @Test
    fun `iraqi phone validation supports Asiacell Zain Korek and Arabic digits`() {
        val (asiaOk, asiaClean) = SecurityValidators.validateIraqiPhoneForCarrier("+964 770 123 4567", CarrierType.ASIACELL)
        assertTrue(asiaOk)
        assertEquals("07701234567", asiaClean)

        val (asiaArabicOk, asiaArabicClean) = SecurityValidators.validateIraqiPhoneForCarrier("٠٧٧١٢٣٤٥٦٧٨", CarrierType.ASIACELL)
        assertTrue(asiaArabicOk)
        assertEquals("07712345678", asiaArabicClean)

        val (zainOk, _) = SecurityValidators.validateIraqiPhoneForCarrier("07801234567", CarrierType.ZAIN_IRAQ)
        assertTrue(zainOk)
        val (zain79Ok, _) = SecurityValidators.validateIraqiPhoneForCarrier("07901234567", CarrierType.ZAIN_IRAQ)
        assertTrue(zain79Ok)

        val (korekOk, _) = SecurityValidators.validateIraqiPhoneForCarrier("07501234567", CarrierType.KOREK)
        assertTrue(korekOk)

        // Mismatched carrier prefix rejected
        val (mismatch, _) = SecurityValidators.validateIraqiPhoneForCarrier("07701234567", CarrierType.KOREK)
        assertFalse(mismatch)
    }

    @Test
    fun `url validator enforces public HTTPS and blocks SSRF private addresses`() {
        assertTrue(SecurityValidators.isSafeExternalHttpsUrl("https://api.earniraq.iq/v1"))
        assertFalse(SecurityValidators.isSafeExternalHttpsUrl("http://api.earniraq.iq/v1"))
        assertFalse(SecurityValidators.isSafeExternalHttpsUrl("javascript:alert(1)"))
        assertFalse(SecurityValidators.isSafeExternalHttpsUrl("https://localhost/admin"))
        assertFalse(SecurityValidators.isSafeExternalHttpsUrl("https://127.0.0.1/internal"))
        assertFalse(SecurityValidators.isSafeExternalHttpsUrl("https://169.254.169.254/latest/meta-data"))
        assertFalse(SecurityValidators.isSafeExternalHttpsUrl("https://10.0.0.1/secret"))
        assertFalse(SecurityValidators.isSafeExternalHttpsUrl("https://192.168.1.5/router"))
        assertFalse(SecurityValidators.isSafeExternalHttpsUrl("https://172.16.0.10/db"))
    }

    @Test
    fun `rate limiter throttles excessive attempts inside window`() {
        val limiter = RateLimiter()
        val now = 1_000_000L
        assertTrue(limiter.tryAcquire("k", 2, 10_000L, now))
        assertTrue(limiter.tryAcquire("k", 2, 10_000L, now + 1000))
        assertFalse(limiter.tryAcquire("k", 2, 10_000L, now + 2000))
        // After window expires, allowed again
        assertTrue(limiter.tryAcquire("k", 2, 10_000L, now + 11_000))
    }
}
