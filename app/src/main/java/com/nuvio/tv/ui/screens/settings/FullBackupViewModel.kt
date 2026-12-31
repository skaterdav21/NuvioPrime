package com.nuvio.tv.ui.screens.settings

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.prime.FullBackupCrypto
import com.nuvio.tv.core.prime.FullBackupStores
import com.nuvio.tv.core.prime.WrongBackupPinException
import com.nuvio.tv.core.runtime.AppRestarter
import com.nuvio.tv.livetv.data.LiveTvPreferences
import com.nuvio.tv.livetv.sync.LiveTvBackupFile
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Makes and restores a full backup: the ordinary backup's setup, plus every sign-in ([FullBackupStores]), locked with a PIN. */
@HiltViewModel
class FullBackupViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val live: LiveTvPreferences,
    private val stores: FullBackupStores,
    private val restarter: AppRestarter
) : ViewModel() {

    /** How a restore ended when the app doesn't start again by itself. */
    enum class Problem { WRONG_PIN, UNREADABLE, FAILED }

    /** The file's name and contents. */
    suspend fun make(pin: String): Pair<String, ByteArray> = withContext(Dispatchers.Default) {
        val all = JSONObject().put(SETUP, live.exportForBackup()).put(STORES, withContext(Dispatchers.IO) { stores.collect() })
        val packed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(all.toString().toByteArray()) } }.toByteArray()
        LiveTvBackupFile.fullFileName() to LiveTvBackupFile.encodeSealed(FullBackupCrypto.seal(packed, pin))
    }

    /** [onDone] gets where it went; null if it couldn't be saved. */
    fun saveOnTv(pin: String, onDone: (String?) -> Unit) = viewModelScope.launch {
        onDone(runCatching {
            val (name, bytes) = make(pin)
            withContext(Dispatchers.IO) { LiveTvBackupFile.saveOnTv(context, bytes, name) }
        }.onFailure { Log.w(TAG, "couldn't make a full backup", it) }.getOrNull())
    }

    /** Opens [backup] and puts everything in it back, then starts the app again. Nothing changes until all of it has been read. */
    fun restore(backup: LiveTvBackupFile.Backup, pin: String, onProblem: (Problem) -> Unit) = viewModelScope.launch {
        val box = backup.sealed ?: return@launch onProblem(Problem.UNREADABLE)
        val (setup, entries) = try {
            withContext(Dispatchers.Default) {
                val all = JSONObject(GZIPInputStream(FullBackupCrypto.open(box, pin).inputStream()).use { String(it.readBytes()) })
                all.getJSONObject(SETUP) to stores.parse(all.getJSONArray(STORES))
            }
        } catch (_: WrongBackupPinException) {
            return@launch onProblem(Problem.WRONG_PIN)
        } catch (e: Exception) {
            Log.w(TAG, "couldn't read a full backup", e)
            return@launch onProblem(Problem.UNREADABLE)
        }
        // Leaving the page must not stop it half way.
        withContext(NonCancellable + Dispatchers.IO) {
            val done = runCatching {
                if (live.canRestoreBackup(setup)) live.importFromBackup(setup)
                stores.apply(entries)
            }.onFailure { Log.w(TAG, "couldn't restore a full backup", it) }.isSuccess
            if (done) {
                delay(SETTLE_MS) // What was saved without waiting reaches the disk before the app stops.
                restarter.restart()
            } else {
                withContext(Dispatchers.Main) { onProblem(Problem.FAILED) }
            }
        }
    }

    private companion object {
        const val TAG = "FullBackup"
        const val SETUP = "setup"
        const val STORES = "stores"
        const val SETTLE_MS = 1_500L
    }
}
