package com.nuvio.tv.retrobox

import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.nuvio.tv.R
import androidx.media3.exoplayer.DefaultLoadControl
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max

/** What the screen says while nothing plays: a string resource and, for errors, what went wrong. */
data class RbStatus(@StringRes val text: Int, val detail: String = "", val standBy: Boolean = false)

/**
 * RetroBox's one session for the whole app: the PlayBox link, the channels, what's tuned and the one player.
 * The side-menu page (guide with a preview) and the full-screen player share it, so going full screen
 * doesn't restart the picture. Channels play straight from TorBox and join each show where it "is" now.
 */
@SuppressLint("StaticFieldLeak") // holds the application context only
object RetroBoxSession {
    private lateinit var app: Context
    /** A surprise in RetroBox shows "Please Stand By" and tries again; it never takes the app down. */
    private val guard = CoroutineExceptionHandler { _, e ->
        android.util.Log.w("RetroBox", "recovered", e)
        status = RbStatus(R.string.retrobox_status_trouble, e.message.orEmpty(), standBy = true)
        scopeRetry()
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + guard)
    private val prefs by lazy { app.getSharedPreferences("retrobox", Context.MODE_PRIVATE) }

    private var _player: ExoPlayer? = null
    val player: ExoPlayer
        get() = _player ?: ExoPlayer.Builder(app)
            .setRenderersFactory(DefaultRenderersFactory(app).setEnableDecoderFallback(true))
            // start as soon as 1.5 s is buffered: channel surfing should feel like TV, not a download
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(12_000, 40_000, 1_500, 3_000).build())
            .build().also { p ->
                p.setAudioAttributes(androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
                p.addListener(listener)
                _player = p
            }

    var link by mutableStateOf<String?>(null)
        private set
    var channels by mutableStateOf<List<RbChannel>>(emptyList())
        private set
    var index by mutableStateOf(0)
        private set
    var tune by mutableStateOf<RbTune?>(null)
        private set
    var status by mutableStateOf<RbStatus?>(RbStatus(R.string.retrobox_status_starting))
        private set
    var buffering by mutableStateOf(true)
        private set
    var bannerUntil by mutableStateOf(0L)
        private set
    var numberEntry by mutableStateOf("")
        private set
    var linkError by mutableStateOf<RbStatus?>(null)
        private set

    // the guide: rows are channels, the selected cell is the program covering [guideCursor]
    var guide by mutableStateOf<List<RbChannel>>(emptyList())
        private set
    var guideStart by mutableStateOf(0.0)
        private set
    var guideRow by mutableStateOf(0)
        private set
    var guideCursor by mutableStateOf(0.0)
        private set

    private var tuneJob: Job? = null
    private var watchJob: Job? = null
    private var numberJob: Job? = null
    private var beatJob: Job? = null
    private var retried = false
    private var started = false

    val current: RbChannel? get() = channels.getOrNull(index)
    private val api: RetroBoxApi? get() = link?.let { RetroBoxApi(it) }

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        link = prefs.getString("link", null)
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            buffering = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
            if (state == Player.STATE_ENDED) onProgramEnded()
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!retried) {
                retried = true
                retune(0)
            } else standBy(RbStatus(R.string.retrobox_status_trouble, standBy = true), 30)
        }
    }

    // ------------------------------------------------------------ link
    fun pair(raw: String) {
        val l = RetroBoxApi.normalize(raw)
        if (l == null) {
            linkError = RbStatus(R.string.retrobox_link_invalid)
            return
        }
        scope.launch {
            linkError = null
            try {
                RetroBoxApi(l).info()
                prefs.edit().putString("link", l).apply()
                link = l
                started = false
                start()
            } catch (e: Exception) {
                linkError = RbStatus(R.string.retrobox_link_unreachable, errorText(e))
            }
        }
    }

    fun forgetLink() {
        stop()
        prefs.edit().remove("link").remove("last").apply()
        link = null
        channels = emptyList()
        guide = emptyList()
        started = false
    }

    private fun errorText(e: Exception): String =
        if (e is RetroBoxError) app.getString(R.string.retrobox_error_http, e.code) else e.message.orEmpty()

    // ------------------------------------------------------------ channels
    /** Load the lineup and tune the last channel (once; later calls only resume the picture). */
    fun start() {
        if (link == null) return
        if (started) {
            if (tune == null || _player?.isPlaying != true) retune(0)
            return
        }
        started = true
        scope.launch {
            status = RbStatus(R.string.retrobox_status_finding)
            try {
                val all = api!!.lineup()
                channels = all
                if (all.isEmpty()) {
                    status = RbStatus(R.string.retrobox_status_empty, standBy = true)
                    return@launch
                }
                index = all.indexOfFirst { it.slug == prefs.getString("last", null) }.takeIf { it >= 0 } ?: 0
                retune(0)
                loadGuide(reset = true)
            } catch (e: Exception) {
                status = RbStatus(R.string.retrobox_status_unreachable, errorText(e), standBy = true)
                started = false
                delay(15_000)
                start()
            }
        }
        beatJob?.cancel()
        beatJob = scope.launch {
            while (isActive) {       // keeps the next program warmed up on PlayBox while a channel is on
                delay(4 * 60_000)
                current?.let { c -> if (_player?.isPlaying == true) api?.heartbeat(c.slug) }
            }
        }
    }

    /** Options > Refresh Channels: reload the lineup and guide from PlayBox (after channels change there). */
    fun forgetLineupAndRestart() {
        stop()
        started = false
        start()
    }

    private var screens = 0
    private var leaveJob: Job? = null

    /** A RetroBox screen (the page or full screen) came up: keep the picture going. */
    fun enter() {
        screens++
        leaveJob?.cancel()
    }

    /** A RetroBox screen went away. Only when neither is left (after a moment, so going full screen and
     * back doesn't blink) does the picture stop. */
    fun leave() {
        screens = (screens - 1).coerceAtLeast(0)
        if (screens > 0) return
        leaveJob?.cancel()
        leaveJob = scope.launch {
            delay(1500)
            if (screens == 0) stop()
        }
    }

    /** Leaving RetroBox: stop the picture (the guide and lineup stay for a quick return). */
    fun stop() {
        tuneJob?.cancel()
        watchJob?.cancel()
        _player?.stop()
        tune = null
    }

    fun flip(delta: Int) {
        if (channels.isEmpty()) return
        index = (index + delta).mod(channels.size)
        retune(550)      // a short wait so several presses flip past channels quickly
    }

    fun goTo(slug: String) {
        val i = channels.indexOfFirst { it.slug == slug }
        if (i < 0) return
        if (i == index && tune?.mode == "program" && _player?.isPlaying == true) return
        index = i
        retune(0)
    }

    fun digit(d: Int) {
        numberEntry = (numberEntry + d).takeLast(3)
        showBanner()
        numberJob?.cancel()
        numberJob = scope.launch {
            delay(1400)
            val n = numberEntry.toIntOrNull()
            numberEntry = ""
            channels.indexOfFirst { it.num == n }.takeIf { it >= 0 }?.let { index = it; retune(0) }
        }
    }

    fun showBanner(ms: Long = 5000) {
        bannerUntil = System.currentTimeMillis() + ms
    }

    /** Ask PlayBox what's on, then play it from where it "is" right now. */
    fun retune(waitMs: Long) {
        val ch = current ?: return
        prefs.edit().putString("last", ch.slug).apply()
        showBanner()
        tuneJob?.cancel()
        watchJob?.cancel()
        tuneJob = scope.launch {
            if (waitMs > 0) delay(waitMs)
            player.stop()
            buffering = true
            status = RbStatus(R.string.retrobox_status_tuning)
            val t = try {
                api!!.tune(ch.slug)
            } catch (e: Exception) {
                standBy(RbStatus(R.string.retrobox_status_signal_lost, errorText(e), standBy = true), 15)
                return@launch
            }
            tune = t
            when (t.mode) {
                "program" -> play(t)
                "intermission" -> intermission(t)
                else -> standBy(RbStatus(R.string.retrobox_status_trouble, standBy = true), secondsUntil(t.resumeAt))
            }
        }
    }

    private fun play(t: RbTune) {
        val url = t.url ?: return standBy(RbStatus(R.string.retrobox_status_trouble, standBy = true), 20)
        retried = false
        // No clock skew: the program started (arrival time - PlayBox's offset) ago, on this box's clock.
        val startMs = t.receivedAtMs - (t.offsetSec * 1000).toLong()
        player.setMediaItem(MediaItem.fromUri(url), max(0L, System.currentTimeMillis() - startMs))
        player.prepare()
        player.playWhenReady = true
        status = null
        val p = t.program ?: return
        watchJob = scope.launch {   // the top of the next slot, in case the file runs long
            delay(max(5_000L, ((p.stop - t.serverNow) * 1000).toLong() - (System.currentTimeMillis() - t.receivedAtMs)))
            retune(0)
        }
    }

    private fun intermission(t: RbTune) {
        _player?.stop()
        status = null
        watchJob = scope.launch {
            delay(max(2_000L, secondsUntil(t.resumeAt) * 1000L))
            retune(0)
        }
    }

    private fun standBy(s: RbStatus, seconds: Int) {
        _player?.stop()
        tune = tune?.copy(mode = "offair")
        status = s
        watchJob?.cancel()
        watchJob = scope.launch {
            delay(max(5, seconds) * 1000L)
            retune(0)
        }
    }

    private fun onProgramEnded() {
        val t = tune ?: return retune(0)
        val p = t.program ?: return retune(0)
        // The file ended before its slot: "up next" until the top of the next slot.
        tune = t.copy(mode = "intermission", resumeAt = p.stop)
        intermission(tune!!)
    }

    private fun scopeRetry() {
        watchJob?.cancel()
        watchJob = scope.launch {
            delay(10_000)
            retune(0)
        }
    }

    fun secondsUntil(epoch: Double): Int = ((epoch * 1000 - System.currentTimeMillis()) / 1000).toInt().coerceAtLeast(0)

    // ------------------------------------------------------------ guide
    fun loadGuide(reset: Boolean = false) {
        val now = System.currentTimeMillis() / 1000.0
        if (reset || guideStart == 0.0) {
            guideStart = now - now % 1800
            guideCursor = now
            guideRow = index
        }
        scope.launch {
            runCatching { api!!.guide(4, guideStart) }.onSuccess { (_, list) ->
                val order = channels.map { it.slug }
                guide = list.filter { it.slug in order }.sortedBy { order.indexOf(it.slug) }
                guideRow = guideRow.coerceIn(0, (guide.size - 1).coerceAtLeast(0))
            }.onFailure {
                delay(8_000)
                if (guide.isEmpty()) loadGuide()
            }
        }
    }

    fun guideSelected(): Pair<RbChannel, RbProgram?>? {
        val ch = guide.getOrNull(guideRow) ?: return null
        return ch to ch.programs.firstOrNull { it.start <= guideCursor && guideCursor < it.stop }
    }

    /** Moves the guide selection. False when it can't go that way (Left at the start hands over to the side menu). */
    fun guideMove(dRow: Int, dCol: Int): Boolean {
        if (guide.isEmpty()) return false
        if (dRow != 0) {
            val next = (guideRow + dRow).coerceIn(0, guide.size - 1)
            if (next == guideRow) return false
            guideRow = next
            return true
        }
        val ch = guide[guideRow]
        val cur = ch.programs.indexOfFirst { it.start <= guideCursor && guideCursor < it.stop }
        val target = ch.programs.getOrNull(cur + dCol) ?: return false
        val now = System.currentTimeMillis() / 1000.0
        if (target.stop <= now) return false
        guideCursor = max(target.start, now)
        val windowEnd = guideStart + WINDOW_SECONDS
        if (target.start >= windowEnd - 900) guideStart += 1800
        if (target.start < guideStart && guideStart - 1800 >= now - now % 1800) guideStart -= 1800
        return true
    }

    /** OK in the guide: true when it tuned something that's on now (the caller goes full screen). */
    fun guideOk(): Boolean {
        val (ch, p) = guideSelected() ?: return false
        if (p != null && p.start > System.currentTimeMillis() / 1000.0) return false
        goTo(ch.slug)
        return true
    }

    const val WINDOW_SECONDS = 2 * 3600.0
}
