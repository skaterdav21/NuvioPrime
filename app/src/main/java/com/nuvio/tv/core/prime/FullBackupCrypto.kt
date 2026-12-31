package com.nuvio.tv.core.prime

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** The PIN doesn't open the backup (or the file was changed: the two can't be told apart). */
class WrongBackupPinException : Exception("wrong backup PIN")

/** What a sealed backup holds: the locked bytes, and what is needed with the PIN to unlock them. */
class SealedBackup(val iterations: Int, val salt: ByteArray, val nonce: ByteArray, val data: ByteArray)

/**
 * Locks a full backup with a PIN: a slow key from the PIN (PBKDF2), then AES-GCM. After Nuvio KE's (Arshad-Kamal) and
 * Arc's (ysosrs123) backups. The key is worked out here because Android's own only came with Android 8.
 */
object FullBackupCrypto {
    const val MIN_PIN = 6
    const val MAX_PIN = 12
    const val ITERATIONS = 600_000
    /** A file that asks for more is refused, so it can't keep the TV busy for minutes. */
    private const val MAX_ITERATIONS = 2_000_000
    private const val HMAC = "HmacSHA256"
    private const val CIPHER = "AES/GCM/NoPadding"
    private val LABEL = "nuvio-prime-full-backup-v1".toByteArray()

    fun isValidPin(pin: String): Boolean = pin.length in MIN_PIN..MAX_PIN && pin.all { it in '0'..'9' }

    fun seal(plain: ByteArray, pin: String, iterations: Int = ITERATIONS): SealedBackup {
        require(isValidPin(pin))
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        return SealedBackup(iterations, salt, nonce, run(Cipher.ENCRYPT_MODE, pin, salt, iterations, nonce, plain))
    }

    fun open(box: SealedBackup, pin: String): ByteArray {
        if (!isValidPin(pin) || box.iterations !in 1..MAX_ITERATIONS) throw WrongBackupPinException()
        return try {
            run(Cipher.DECRYPT_MODE, pin, box.salt, box.iterations, box.nonce, box.data)
        } catch (_: GeneralSecurityException) {
            throw WrongBackupPinException()
        }
    }

    private fun run(mode: Int, pin: String, salt: ByteArray, iterations: Int, nonce: ByteArray, data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(mode, SecretKeySpec(key(pin.toByteArray(), salt, iterations), "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(LABEL)
        return cipher.doFinal(data)
    }

    /** PBKDF2 with HMAC-SHA256 (RFC 8018), one block: 32 bytes. */
    internal fun key(pin: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
        val mac = Mac.getInstance(HMAC).apply { init(SecretKeySpec(pin, HMAC)) }
        mac.update(salt)
        var step = mac.doFinal(byteArrayOf(0, 0, 0, 1))
        val out = step.copyOf()
        repeat(iterations - 1) {
            step = mac.doFinal(step)
            for (i in out.indices) out[i] = (out[i].toInt() xor step[i].toInt()).toByte()
        }
        return out
    }
}
