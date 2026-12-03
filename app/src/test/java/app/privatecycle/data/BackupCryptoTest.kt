package app.privatecycle.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupCryptoTest {
    private val data = "{\"entries\":[]} some period data".toByteArray()

    @Test
    fun roundTrip() {
        val blob = BackupCrypto.encrypt(data, "correct horse".toCharArray(), iterations = 20_000)
        assertArrayEquals(data, BackupCrypto.decrypt(blob, "correct horse".toCharArray()))
    }

    @Test
    fun wrongPassphraseIsRejected() {
        val blob = BackupCrypto.encrypt(data, "correct horse".toCharArray(), iterations = 20_000)
        expectBackupError("Wrong passphrase") { BackupCrypto.decrypt(blob, "wrong horse".toCharArray()) }
    }

    @Test
    fun tamperingIsDetected() {
        val blob = BackupCrypto.encrypt(data, "pw123456".toCharArray(), iterations = 20_000)
        blob[blob.size - 20] = (blob[blob.size - 20] + 1).toByte()
        expectBackupError("Wrong passphrase") { BackupCrypto.decrypt(blob, "pw123456".toCharArray()) }
    }

    @Test
    fun randomFileIsRejected() {
        expectBackupError("isn't a Cycle backup") { BackupCrypto.decrypt(ByteArray(100) { 7 }, "x".toCharArray()) }
    }

    private fun expectBackupError(fragment: String, block: () -> Unit) {
        try {
            block(); fail("expected BackupException")
        } catch (e: BackupException) {
            assertEquals(true, e.message!!.contains(fragment))
        }
    }
}
