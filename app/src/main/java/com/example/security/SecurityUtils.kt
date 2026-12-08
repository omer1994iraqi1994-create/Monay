package com.example.security

import android.content.Context
import android.provider.Settings
import com.example.data.model.CarrierType
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic password hashing & constant-time verification using PBKDF2WithHmacSHA256.
 * Never stores or compares plaintext passwords.
 */
object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    private val secureRandom = SecureRandom()

    data class HashedSecret(val hashBase64: String, val saltBase64: String)

    fun hashSecret(plain: String, iterations: Int = ITERATIONS): HashedSecret {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val hash = derive(plain.toCharArray(), salt, iterations)
        return HashedSecret(
            hashBase64 = encodeB64(hash),
            saltBase64 = encodeB64(salt)
        )
    }

    fun verifySecret(plain: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (plain.isEmpty() || storedHashBase64.isBlank() || storedSaltBase64.isBlank()) return false
        return try {
            val salt = decodeB64(storedSaltBase64)
            val expected = decodeB64(storedHashBase64)
            val actual = derive(plain.toCharArray(), salt, ITERATIONS)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateReferralCode(seed: String): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val bytes = ByteArray(6)
        secureRandom.nextBytes(bytes)
        val suffix = bytes.map { b -> alphabet[(b.toInt() and 0xFF) % alphabet.length] }.joinToString("")
        val prefix = seed.filter { it.isLetterOrDigit() }.uppercase(Locale.US).take(2).ifEmpty { "IQ" }
        return "EI$prefix$suffix"
    }

    fun generateReferenceNumber(prefix: String = "EI"): String {
        val bytes = ByteArray(4)
        secureRandom.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02X".format(it) }
        val tail = (System.currentTimeMillis() % 100000L).toString().padStart(5, '0')
        return "$prefix-$tail-$hex"
    }

    fun generateVerificationCode(): String {
        val code = 100_000 + secureRandom.nextInt(900_000)
        return code.toString()
    }

    fun computeDeviceFingerprintHash(context: Context): String {
        val rawId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "fallback-device-id" }
        return sha256Hex("earn_iraq_v1::$rawId")
    }

    private fun derive(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encodeB64(bytes: ByteArray): String =
        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

    private fun decodeB64(str: String): ByteArray =
        android.util.Base64.decode(str, android.util.Base64.NO_WRAP)
}

/**
 * Input validation & sanitization preventing malformed data, invalid Iraqi phone numbers,
 * weak passwords, and unsafe/SSRF external URLs.
 */
object SecurityValidators {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_\\.\\u0600-\\u06FF]{3,24}$")

    fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.US)

    fun isValidEmail(raw: String): Boolean {
        val clean = normalizeEmail(raw)
        return clean.length in 5..120 && EMAIL_REGEX.matches(clean)
    }

    fun isValidUsername(raw: String): Boolean = USERNAME_REGEX.matches(raw.trim())

    fun isValidFullName(raw: String): Boolean {
        val clean = raw.trim()
        return clean.length in 2..60
    }

    fun validatePasswordStrength(password: String): String? {
        if (password.length < 8) return "كلمة المرور يجب أن تكون 8 أحرف على الأقل."
        if (password.length > 72) return "كلمة المرور طويلة جداً (الحد الأقصى 72 حرفاً)."
        if (!password.any { it.isUpperCase() }) return "أضف حرفاً إنجليزياً كبيراً واحداً على الأقل (A-Z)."
        if (!password.any { it.isLowerCase() }) return "أضف حرفاً إنجليزياً صغيراً واحداً على الأقل (a-z)."
        if (!password.any { it.isDigit() }) return "أضف رقماً واحداً على الأقل (0-9)."
        return null
    }

    /**
     * Converts Arabic-Indic digits (٠١٢٣٤٥٦٧٨٩) and +964 / 00964 prefixes to canonical 11-digit 07XXXXXXXXX format.
     */
    fun normalizeIraqiPhone(raw: String): String {
        val western = buildString {
            raw.forEach { ch ->
                when (ch) {
                    in '٠'..'٩' -> append((ch - '٠').toString())
                    in '۰'..'۹' -> append((ch - '۰').toString())
                    in '0'..'9' -> append(ch)
                }
            }
        }
        return when {
            western.startsWith("009647") && western.length == 15 -> "0" + western.substring(5)
            western.startsWith("9647") && western.length == 13 -> "0" + western.substring(3)
            western.startsWith("7") && western.length == 10 -> "0$western"
            else -> western
        }
    }

    fun validateIraqiPhoneForCarrier(raw: String, carrier: CarrierType): Pair<Boolean, String> {
        val phone = normalizeIraqiPhone(raw)
        if (phone.length != 11 || !phone.startsWith("07")) {
            return false to "رقم الهاتف العراقي يجب أن يتكون من 11 رقماً ويبدأ بـ 07."
        }
        val validPrefix = when (carrier) {
            CarrierType.ASIACELL -> phone.startsWith("077")
            CarrierType.ZAIN_IRAQ -> phone.startsWith("078") || phone.startsWith("079")
            CarrierType.KOREK -> phone.startsWith("075")
        }
        return if (validPrefix) {
            true to phone
        } else {
            val expected = when (carrier) {
                CarrierType.ASIACELL -> "077"
                CarrierType.ZAIN_IRAQ -> "078 أو 079"
                CarrierType.KOREK -> "075"
            }
            false to "أرقام ${carrier.titleAr} تبدأ عادةً بـ $expected."
        }
    }

    /**
     * Validates an external HTTPS URL, blocking non-HTTPS schemes, loopback, link-local,
     * and RFC1918 private networks to prevent unsafe redirects or SSRF.
     */
    fun isSafeExternalHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return true
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            if (scheme != "https") return false
            val host = uri.host?.lowercase(Locale.US) ?: return false
            if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host.endsWith(".local")) {
                return false
            }
            if (host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")) {
                return false
            }
            if (host.startsWith("172.")) {
                val secondOctet = host.split(".").getOrNull(1)?.toIntOrNull()
                if (secondOctet != null && secondOctet in 16..31) return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Thread-safe sliding-window rate limiter protecting auth, task submission, and redemption actions.
 */
class RateLimiter {
    private val buckets = ConcurrentHashMap<String, ArrayDeque<Long>>()

    @Synchronized
    fun tryAcquire(
        key: String,
        maxRequests: Int,
        windowMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val queue = buckets.getOrPut(key) { ArrayDeque() }
        while (queue.isNotEmpty() && nowMs - queue.first() > windowMs) {
            queue.removeFirst()
        }
        if (queue.size >= maxRequests) return false
        queue.addLast(nowMs)
        return true
    }

    @Synchronized
    fun remainingCooldownSeconds(
        key: String,
        maxRequests: Int,
        windowMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val queue = buckets[key] ?: return 0L
        while (queue.isNotEmpty() && nowMs - queue.first() > windowMs) {
            queue.removeFirst()
        }
        if (queue.size < maxRequests) return 0L
        val oldest = queue.firstOrNull() ?: return 0L
        return ((windowMs - (nowMs - oldest)).coerceAtLeast(0L) / 1000L) + 1L
    }

    @Synchronized
    fun reset(key: String) {
        buckets.remove(key)
    }
}
