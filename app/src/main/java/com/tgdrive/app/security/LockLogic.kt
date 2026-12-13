package com.tgdrive.app.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** The rules of the app lock, kept free of Android so they can be tested. */
object LockLogic {
    const val PIN_LENGTH = 4
    private const val ITERATIONS = 100_000

    fun isValidPin(pin: String): Boolean = pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }

    /** Turns a PIN into "salt:hash" (both hex). The PIN itself is never stored. */
    fun newHash(pin: String, salt: ByteArray = randomSalt()): String =
        toHex(salt) + ":" + toHex(derive(pin, salt))

    fun matches(pin: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val salt = fromHex(parts[0]) ?: return false
        val expected = fromHex(parts[1]) ?: return false
        return MessageDigest.isEqual(derive(pin, salt), expected)
    }

    /** After every 5th wrong PIN in a row the app makes you wait: 30 s, then 60 s, and so on up to 5 minutes. */
    fun lockoutMillis(failures: Int): Long {
        if (failures < 5 || failures % 5 != 0) return 0L
        return minOf(30_000L * (failures / 5), 300_000L)
    }

    /** True when the app was left long enough ago that it should ask for the PIN again. */
    fun shouldLock(leftAtMs: Long?, nowMs: Long, delayMs: Long): Boolean =
        leftAtMs != null && nowMs - leftAtMs >= delayMs

    private fun randomSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    private fun derive(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256))
            .encoded

    private fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private fun fromHex(text: String): ByteArray? {
        if (text.isEmpty() || text.length % 2 != 0) return null
        return try {
            ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        } catch (e: NumberFormatException) {
            null
        }
    }
}
