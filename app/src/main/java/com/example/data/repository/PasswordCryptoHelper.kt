package com.example.data.repository

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordCryptoHelper {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun normalizePhone(raw: String): String = raw.filter { it.isDigit() }.takeLast(15)

    fun normalizeIdentifier(raw: String): String {
        val trimmed = raw.trim()
        val hasLetters = trimmed.any { it.isLetter() }
        return if (hasLetters) {
            trimmed.lowercase().take(60)
        } else {
            val digits = normalizePhone(trimmed)
            if (digits.length >= 7) digits else trimmed.lowercase().take(60)
        }
    }

    fun identifiersMatch(entered: String, stored: String): Boolean {
        val e = normalizeIdentifier(entered)
        val s = normalizeIdentifier(stored)
        if (e.isBlank() || s.isBlank()) return false
        if (e == s) return true
        val eDigits = normalizePhone(entered)
        val sDigits = normalizePhone(stored)
        return eDigits.length >= 7 && sDigits.length >= 7 && eDigits == sDigits
    }

    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password.toCharArray(), salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)
        return "$saltB64:$hashB64"
    }

    fun verifyPassword(password: String, storedValue: String): Boolean {
        val parts = storedValue.split(":")
        if (parts.size != 2) return false
        return try {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expectedHash = Base64.decode(parts[1], Base64.NO_WRAP)
            val actualHash = pbkdf2(password.toCharArray(), salt)
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: Exception) {
            false
        }
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
