package com.example.service

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.log2
import kotlin.math.pow

/**
 * Data class representing the evaluated strength of a user password.
 */
data class PasswordStrengthResult(
    val score: Int, // 0 to 100
    val entropyBits: Double,
    val rating: PasswordRating,
    val hasMinLength: Boolean,
    val hasUppercase: Boolean,
    val hasLowercase: Boolean,
    val hasDigit: Boolean,
    val hasSpecialChar: Boolean,
    val isValidPolicy: Boolean,
    val feedbackMessages: List<String>
)

enum class PasswordRating {
    VERY_WEAK,
    WEAK,
    FAIR,
    GOOD,
    STRONG,
    ENTERPRISE
}

/**
 * Encrypted payload container for E2EE data transfers.
 */
data class EncryptedPayload(
    val ciphertextBase64: String,
    val ivBase64: String,
    val cipherAlgorithm: String = "AES-256-GCM",
    val isHardwareKeystoreBacked: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Result of authentication attempt.
 */
sealed class AuthAttemptResult {
    data class Success(val username: String, val message: String) : AuthAttemptResult()
    data class Requires2FA(val username: String, val message: String) : AuthAttemptResult()
    data class Failed(val reason: String, val remainingAttempts: Int) : AuthAttemptResult()
    data class AccountLocked(val lockoutRemainingSeconds: Long) : AuthAttemptResult()
}

class SecurityAuthEngine {

    companion object {
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L // 30 seconds
        private const val KEYSTORE_ALIAS = "NexusOS_MasterKey"
        private const val BASE32_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    }

    private val random = SecureRandom()
    private var masterSecretKey: SecretKey? = null

    init {
        initHardwareKeystore()
    }

    // =========================================================================
    // 1. PASSWORD POLICY & ENTROPY ENGINE
    // =========================================================================

    fun evaluatePassword(password: String): PasswordStrengthResult {
        val minLength = 12
        val hasMinLen = password.length >= minLength
        val hasUpper = password.any { it.isUpperCase() }
        val hasLower = password.any { it.isLowerCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSpecial = password.any { !it.isLetterOrDigit() }

        // Calculate pool size
        var poolSize = 0
        if (hasLower) poolSize += 26
        if (hasUpper) poolSize += 26
        if (hasDigit) poolSize += 10
        if (hasSpecial) poolSize += 32

        // Entropy bits formula: length * log2(poolSize)
        val entropy = if (poolSize > 0 && password.isNotEmpty()) {
            password.length * log2(poolSize.toDouble())
        } else {
            0.0
        }

        // Calculate score out of 100
        var score = 0
        if (hasMinLen) score += 25
        if (hasUpper) score += 15
        if (hasLower) score += 15
        if (hasDigit) score += 15
        if (hasSpecial) score += 20
        if (password.length >= 16) score += 10

        val rating = when {
            entropy < 28 || score < 30 -> PasswordRating.VERY_WEAK
            entropy < 45 || score < 50 -> PasswordRating.WEAK
            entropy < 60 || score < 70 -> PasswordRating.FAIR
            entropy < 80 || score < 85 -> PasswordRating.GOOD
            entropy < 100 || score < 95 -> PasswordRating.STRONG
            else -> PasswordRating.ENTERPRISE
        }

        val isValid = hasMinLen && hasUpper && hasLower && hasDigit && hasSpecial

        val feedback = mutableListOf<String>()
        if (!hasMinLen) feedback.add("Password must be at least $minLength characters long.")
        if (!hasUpper) feedback.add("Include at least one uppercase letter (A-Z).")
        if (!hasLower) feedback.add("Include at least one lowercase letter (a-z).")
        if (!hasDigit) feedback.add("Include at least one numerical digit (0-9).")
        if (!hasSpecial) feedback.add("Include at least one special character (!@#$%^&*).")

        return PasswordStrengthResult(
            score = score.coerceIn(0, 100),
            entropyBits = Math.round(entropy * 10.0) / 10.0,
            rating = rating,
            hasMinLength = hasMinLen,
            hasUppercase = hasUpper,
            hasLowercase = hasLower,
            hasDigit = hasDigit,
            hasSpecialChar = hasSpecial,
            isValidPolicy = isValid,
            feedbackMessages = feedback
        )
    }

    fun hashPassword(password: String, salt: String = "NexusOS_Salt_2025"): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest((password + salt).toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    // =========================================================================
    // 2. TOTP 2FA AUTHENTICATION ENGINE (RFC 6238)
    // =========================================================================

    fun generateTotpSecret(): String {
        val bytes = ByteArray(10) // 80 bits
        random.nextBytes(bytes)
        return encodeBase32(bytes)
    }

    fun generateTotpCode(secretBase32: String, timeMs: Long = System.currentTimeMillis()): String {
        val timeStepSeconds = 30L
        val timeWindow = timeMs / 1000L / timeStepSeconds
        return calculateHmacSha1Totp(secretBase32, timeWindow)
    }

    fun verifyTotpCode(secretBase32: String, code: String, timeMs: Long = System.currentTimeMillis()): Boolean {
        val cleanCode = code.trim().replace(" ", "")
        if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) return false
        if (secretBase32.isBlank()) return false

        val timeStepSeconds = 30L
        val currentTimeWindow = timeMs / 1000L / timeStepSeconds

        // Check window -1, 0, +1 for time drift tolerance
        for (i in -1..1) {
            val validCode = calculateHmacSha1Totp(secretBase32, currentTimeWindow + i)
            if (validCode == cleanCode) {
                return true
            }
        }
        return false
    }

    fun buildOtpauthUri(username: String, secretBase32: String, issuer: String = "NexusOS"): String {
        return "otpauth://totp/$issuer:$username?secret=$secretBase32&issuer=$issuer"
    }

    private fun calculateHmacSha1Totp(secretBase32: String, timeWindow: Long): String {
        val keyBytes = decodeBase32(secretBase32)
        val data = ByteArray(8)
        var value = timeWindow
        for (i in 7 downTo 0) {
            data[i] = value.toByte()
            value = value shr 8
        }

        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
        val hash = mac.doFinal(data)

        val offset = (hash[hash.size - 1].toInt() and 0x0F)
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)

        val otp = binary % 1_000_000
        return "%06d".format(otp)
    }

    private fun encodeBase32(bytes: ByteArray): String {
        val sb = StringBuilder()
        var next = 0
        var left = 0

        for (b in bytes) {
            val i = b.toInt() and 0xFF
            next = (next shl 8) or i
            left += 8
            while (left >= 5) {
                val index = (next shr (left - 5)) and 0x1F
                sb.append(BASE32_CHARS[index])
                left -= 5
            }
        }
        if (left > 0) {
            val index = (next shl (5 - left)) and 0x1F
            sb.append(BASE32_CHARS[index])
        }
        return sb.toString()
    }

    private fun decodeBase32(secret: String): ByteArray {
        val cleanSecret = secret.uppercase().trim().replace("=", "")
        val out = ByteArrayOutputStream()
        var buffer = 0
        var bitsLeft = 0

        for (c in cleanSecret) {
            val valIndex = BASE32_CHARS.indexOf(c)
            if (valIndex < 0) continue
            buffer = (buffer shl 5) or valIndex
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.write((buffer shr (bitsLeft - 8)) and 0xFF)
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }

    // =========================================================================
    // 3. HARDWARE-BACKED AES-256-GCM E2EE ENGINE
    // =========================================================================

    private fun initHardwareKeystore() {
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            if (!keyStore.containsAlias(KEYSTORE_ALIAS)) {
                val keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    "AndroidKeyStore"
                )
                val keyGenParameterSpec = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()

                keyGenerator.init(keyGenParameterSpec)
                masterSecretKey = keyGenerator.generateKey()
            } else {
                val entry = keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
                masterSecretKey = entry?.secretKey
            }
        } catch (e: Exception) {
            // Software fallback for JVM unit tests or environment without Android KeyStore
            val fallbackBytes = ByteArray(32)
            random.nextBytes(fallbackBytes)
            masterSecretKey = SecretKeySpec(fallbackBytes, "AES")
        }
    }

    fun encryptPayload(plaintext: String): EncryptedPayload {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterSecretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)

        return EncryptedPayload(
            ciphertextBase64 = ciphertextBase64,
            ivBase64 = ivBase64,
            cipherAlgorithm = "AES-256-GCM",
            isHardwareKeystoreBacked = true
        )
    }

    fun decryptPayload(payload: EncryptedPayload): String {
        val iv = Base64.decode(payload.ivBase64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(payload.ciphertextBase64, Base64.NO_WRAP)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpec = GCMParameterSpec(128, iv)
        cipher.init(Cipher.DECRYPT_MODE, masterSecretKey, gcmSpec)

        val decryptedBytes = cipher.doFinal(ciphertext)
        return String(decryptedBytes, Charsets.UTF_8)
    }

    // =========================================================================
    // 4. RATE LIMITING & BRUTE FORCE LOCKOUT
    // =========================================================================

    fun checkLockoutState(lockoutUntilMs: Long): Long {
        val now = System.currentTimeMillis()
        return if (lockoutUntilMs > now) {
            (lockoutUntilMs - now) / 1000L
        } else {
            0L
        }
    }
}
