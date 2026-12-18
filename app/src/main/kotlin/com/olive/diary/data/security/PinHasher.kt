package com.olive.diary.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Result of hashing a secret PIN or 4-dot pattern with a fresh random salt. */
data class PinHashResult(
    val hashBase64: String,
    val saltBase64: String,
)

/**
 * Hashes and verifies 4-to-6 digit numeric PINs and 4-dot 3x3 lock patterns
 * using PBKDF2WithHmacSHA256 and a random 16-byte salt.
 */
object PinHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    const val REQUIRED_PATTERN_DOTS = 4
    private val secureRandom = SecureRandom()

    fun isValidPin(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it.isDigit() }

    fun isValidPattern(dots: List<Int>): Boolean =
        dots.size == REQUIRED_PATTERN_DOTS &&
            dots.all { it in 0..8 } &&
            dots.distinct().size == REQUIRED_PATTERN_DOTS

    fun hashPin(pin: String): PinHashResult {
        require(isValidPin(pin)) { "PIN must be 4 to 6 numeric digits." }
        return hashSecret(pin)
    }

    fun verifyPin(
        pin: String,
        saltBase64: String,
        expectedHashBase64: String,
    ): Boolean {
        if (!isValidPin(pin)) return false
        return verifySecret(pin, saltBase64, expectedHashBase64)
    }

    fun hashPattern(dots: List<Int>): PinHashResult {
        require(isValidPattern(dots)) { "Pattern must connect exactly 4 distinct dots." }
        return hashSecret(canonicalPattern(dots))
    }

    fun verifyPattern(
        dots: List<Int>,
        saltBase64: String,
        expectedHashBase64: String,
    ): Boolean {
        if (!isValidPattern(dots)) return false
        return verifySecret(canonicalPattern(dots), saltBase64, expectedHashBase64)
    }

    private fun canonicalPattern(dots: List<Int>): String =
        "pattern:${dots.joinToString("-")}"

    private fun hashSecret(secret: String): PinHashResult {
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = deriveKey(secret, salt)
        return PinHashResult(
            hashBase64 = Base64.getEncoder().encodeToString(derived),
            saltBase64 = Base64.getEncoder().encodeToString(salt),
        )
    }

    private fun verifySecret(
        secret: String,
        saltBase64: String,
        expectedHashBase64: String,
    ): Boolean {
        val salt = runCatching { Base64.getDecoder().decode(saltBase64) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(expectedHashBase64) }.getOrNull()
            ?: return false
        val actual = deriveKey(secret, salt)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun deriveKey(secret: String, salt: ByteArray): ByteArray {
        val chars = secret.toCharArray()
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}
