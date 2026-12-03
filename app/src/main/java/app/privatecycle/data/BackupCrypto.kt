package app.privatecycle.data

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupException(message: String) : Exception(message)

/**
 * Backup file format (all big-endian):
 *   "PCBK" magic (4) | format version (1) | PBKDF2 iterations (4) | salt (16) | IV (12) | AES-256-GCM ciphertext+tag
 *
 * The key is derived from the passphrase with PBKDF2-HMAC-SHA256. The header is
 * authenticated as AAD, so any tampering or a wrong passphrase is detected.
 */
object BackupCrypto {
    private val MAGIC = byteArrayOf('P'.code.toByte(), 'C'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
    private const val FORMAT: Byte = 1
    const val DEFAULT_ITERATIONS = 310_000
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val HEADER_LEN = 4 + 1 + 4 + SALT_LEN + IV_LEN
    private const val TAG_BITS = 128

    fun encrypt(plain: ByteArray, passphrase: CharArray, iterations: Int = DEFAULT_ITERATIONS): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(random::nextBytes)
        val iv = ByteArray(IV_LEN).also(random::nextBytes)
        val header = ByteBuffer.allocate(HEADER_LEN)
            .put(MAGIC).put(FORMAT).putInt(iterations).put(salt).put(iv)
            .array()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(header)
        return header + cipher.doFinal(plain)
    }

    fun decrypt(data: ByteArray, passphrase: CharArray): ByteArray {
        if (data.size < HEADER_LEN + TAG_BITS / 8 || !data.copyOfRange(0, 4).contentEquals(MAGIC)) {
            throw BackupException("This file isn't a Cycle backup.")
        }
        val buf = ByteBuffer.wrap(data)
        buf.position(4)
        val format = buf.get()
        if (format != FORMAT) throw BackupException("This backup was made by a newer version of the app.")
        val iterations = buf.getInt()
        if (iterations !in 10_000..10_000_000) throw BackupException("This backup file is damaged.")
        val salt = ByteArray(SALT_LEN).also { buf.get(it) }
        val iv = ByteArray(IV_LEN).also { buf.get(it) }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(data, 0, HEADER_LEN)
        return try {
            cipher.doFinal(data, HEADER_LEN, data.size - HEADER_LEN)
        } catch (e: AEADBadTagException) {
            throw BackupException("Wrong passphrase, or the file is damaged.")
        }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, iterations, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
