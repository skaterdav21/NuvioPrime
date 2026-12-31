package com.nuvio.tv.core.prime

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.nuvio.tv.livetv.sync.LiveTvBackupFile
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FullBackupTest {
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    @Test fun `the key matches the published PBKDF2 examples`() {
        assertEquals("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b", hex(FullBackupCrypto.key("password".toByteArray(), "salt".toByteArray(), 1)))
        assertEquals("c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a", hex(FullBackupCrypto.key("password".toByteArray(), "salt".toByteArray(), 4096)))
    }

    @Test fun `only the right PIN opens a backup, and a changed file doesn't open`() {
        val box = FullBackupCrypto.seal("a sign-in".toByteArray(), "482913", iterations = 1000)
        assertEquals("a sign-in", String(FullBackupCrypto.open(box, "482913")))
        assertThrows(WrongBackupPinException::class.java) { FullBackupCrypto.open(box, "482914") }
        assertThrows(WrongBackupPinException::class.java) { FullBackupCrypto.open(box, "12") }
        box.data[0] = (box.data[0].toInt() xor 1).toByte()
        assertThrows(WrongBackupPinException::class.java) { FullBackupCrypto.open(box, "482913") }
    }

    @Test fun `a PIN is 6 to 12 digits`() {
        assertTrue(FullBackupCrypto.isValidPin("123456"))
        for (bad in listOf("", "12345", "1234567890123", "12345a")) assertFalse(bad, FullBackupCrypto.isValidPin(bad))
    }

    @Test fun `the file gives away nothing without the PIN`() {
        val box = FullBackupCrypto.seal("simkl-token".toByteArray(), "482913", iterations = 1000)
        val bytes = LiveTvBackupFile.encodeSealed(box, now = 42L)
        assertFalse("simkl-token" in String(bytes))
        val read = LiveTvBackupFile.decode(bytes)!!
        assertEquals(42L, read.createdAt)
        assertEquals(0, read.data.length())
        assertEquals("simkl-token", String(FullBackupCrypto.open(assertNotNullAnd(read.sealed), "482913")))
    }

    private fun assertNotNullAnd(box: SealedBackup?): SealedBackup { assertNotNull(box); return box!! }

    @Test fun `every kind of setting comes back with its type`() {
        val values: Map<String, Any?> = mapOf(
            "on" to true, "count" to 7, "time" to Long.MAX_VALUE, "size" to 1.1f, "exact" to 0.1, "name" to "Ünï \"x\"\n",
            "keys" to setOf("b", "a"), "raw" to byteArrayOf(1, -1)
        )
        val back = FullBackupValues.decode(JSONObject(FullBackupValues.encode(values).toString()))
        assertArrayEquals(byteArrayOf(1, -1), back["raw"] as ByteArray)
        assertEquals(values - "raw", back - "raw")
    }

    @Test fun `a restored file holds what was saved and nothing else`() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("full_backup_test", 0)
        prefs.edit().putString("old", "x").commit()
        FullBackupValues.replace(prefs, mapOf("new" to "y", "n" to 3L))
        assertEquals(mapOf("new" to "y", "n" to 3L), prefs.all)
        val store = mutablePreferencesOf()
        FullBackupValues.write(store, mapOf("theme" to "NOTFLIX"))
        assertEquals("NOTFLIX", store[stringPreferencesKey("theme")])
    }

    @Test fun `an unknown kind of setting stops the restore`() {
        assertThrows(IllegalStateException::class.java) { FullBackupValues.decode(JSONObject("""{"k":{"t":"?","v":1}}""")) }
    }
}
