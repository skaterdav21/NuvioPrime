package com.nuvio.tv.core.subtitles

import android.content.Context
import android.content.SharedPreferences
import com.nuvio.tv.core.discover.ask.AskConfig
import com.nuvio.tv.core.discover.ask.AskConnectors
import com.nuvio.tv.core.discover.ask.AskFailure
import com.nuvio.tv.core.discover.ask.AskHttpResponse
import com.nuvio.tv.core.discover.ask.AskKeyVault
import com.nuvio.tv.core.discover.ask.AskReply
import com.nuvio.tv.core.discover.ask.AskSpend
import com.nuvio.tv.core.discover.ask.OkHttpAskTransport
import com.nuvio.tv.core.discover.ask.askReplyCostMicroUsd
import com.nuvio.tv.core.discover.ask.askReserveMicroUsd
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val BATCH = 25
private const val REQUESTS_AT_ONCE = 3
private const val KEPT_LINES = 6_000
private const val GATHER_MS = 1_200L
private const val FIRST_WAIT_MS = 4_000L
private const val LONGEST_WAIT_MS = 60_000L
/** A line the model left out isn't asked for again before this. */
private const val SKIPPED_REST_MS = 30_000L

/**
 * Translates subtitles while they play, with the AI key set up in Discover and inside its daily limit. Only the words
 * are sent, never the timing. Lines are asked for ahead of time in batches and remembered until the app closes.
 */
@Singleton
class SubtitleTranslation @Inject constructor(
    @ApplicationContext context: Context,
    vault: AskKeyVault,
    private val spend: AskSpend,
    private val transport: OkHttpAskTransport
) {
    private class Line(val language: String, val text: String) {
        override fun equals(other: Any?) = other is Line && other.language == language && other.text == text
        override fun hashCode() = 31 * language.hashCode() + text.hashCode()
    }

    private val prefs = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val known = object : LinkedHashMap<Line, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Line, String>) = size > KEPT_LINES
    }
    private val waiting = LinkedHashSet<Line>()
    private val asked = HashMap<Line, Long>()
    private var running = 0
    private var sender: Job? = null
    private var restUntil = 0L
    private var failures = 0
    /** A problem only the viewer can fix (a refused key, the day's limit): nothing is sent until the next video. */
    private var stopped = false

    @Volatile private var config: AskConfig? = null

    private val _enabled = MutableStateFlow(prefs.getBoolean(ENABLED, false))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private val _hasKey = MutableStateFlow(false)
    val hasKey: StateFlow<Boolean> = _hasKey.asStateFlow()

    /** New translations are ready: what is on screen can be drawn again. */
    val ready = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val problems = MutableSharedFlow<AskFailure>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    // Held here: the preferences keep only a weak reference to it. Setup Sync and the phone write the file directly.
    private val changes = SharedPreferences.OnSharedPreferenceChangeListener { from, key ->
        if (key == null || key == ENABLED) _enabled.value = from.getBoolean(ENABLED, false)
    }

    val active: Boolean get() = _enabled.value && config != null

    init {
        prefs.registerOnSharedPreferenceChangeListener(changes)
        scope.launch {
            vault.keys.collect { keys ->
                config = keys.activeConfig
                _hasKey.value = config != null
                synchronized(lock) { stopped = false }
            }
        }
    }

    fun setEnabled(on: Boolean) {
        prefs.edit().putBoolean(ENABLED, on).apply()
        _enabled.value = on
    }

    /** A new video: problems from the last one are tried again, and its lines still waiting are dropped. */
    fun startVideo() = synchronized(lock) {
        stopped = false
        failures = 0
        restUntil = 0L
        waiting.clear()
    }

    /** [text] in [language], or null while it isn't known. */
    fun known(text: String, language: String): String? {
        val key = subtitleLineKey(text)
        if (!hasWords(key)) return text
        return synchronized(lock) { known[Line(language, key)] }
    }

    /** Asks for [texts] in [language]; [now] when they are on screen, else gathered with what follows. */
    fun want(texts: Collection<String>, language: String, now: Boolean) {
        if (!active || texts.isEmpty()) return
        val clock = System.currentTimeMillis()
        val first = synchronized(lock) {
            if (stopped) return
            val lines = texts.map { Line(language, subtitleLineKey(it)) }.filter { line ->
                hasWords(line.text) && line !in known && (asked[line]?.let { clock - it > SKIPPED_REST_MS } ?: true)
            }.distinct()
            if (lines.isEmpty()) return
            if (now) { // on screen: in front of everything still waiting
                val rest = waiting.filter { it !in lines }
                waiting.clear(); waiting.addAll(lines); waiting.addAll(rest)
            } else waiting.addAll(lines)
            asked.isEmpty()
        }
        send(if (now || first) 0L else GATHER_MS)
    }

    private fun send(afterMs: Long) {
        synchronized(lock) {
            if (sender?.isActive == true && afterMs > 0L) return
            sender?.cancel()
            sender = scope.launch {
                delay(afterMs)
                while (true) {
                    val rest = synchronized(lock) { restUntil - System.currentTimeMillis() }
                    if (rest > 0) delay(rest)
                    val batch = take() ?: return@launch
                    scope.launch { translate(batch) }
                }
            }
        }
    }

    /** The next lines to send, or null when none wait or enough requests are on their way. */
    private fun take(): List<Line>? = synchronized(lock) {
        if (stopped || running >= REQUESTS_AT_ONCE) return null
        val language = waiting.firstOrNull()?.language ?: return null
        val batch = waiting.filter { it.language == language }.take(BATCH)
        waiting.removeAll(batch.toSet())
        val clock = System.currentTimeMillis()
        batch.forEach { asked[it] = clock }
        if (asked.size > KEPT_LINES) asked.entries.removeAll { clock - it.value > SKIPPED_REST_MS }
        running++
        batch
    }

    private suspend fun translate(batch: List<Line>) {
        val outcome = runCatching { ask(batch) }.getOrElse { AskReply.Failed(AskFailure.NETWORK) }
        val translated = (outcome as? AskReply.Text)?.let { readSubtitleTranslation(it.text) }.orEmpty()
        val failure = (outcome as? AskReply.Failed)?.failure ?: AskFailure.BAD_ANSWER.takeIf { translated.isEmpty() }
        var tell = false
        synchronized(lock) {
            running--
            if (failure == null) {
                failures = 0
                batch.forEachIndexed { index, line -> translated[index]?.let { known[line] = it } }
            } else {
                batch.forEach(asked::remove)
                if (failure in FINAL || failures >= GIVE_UP_AFTER) {
                    tell = !stopped
                    stopped = true
                    waiting.clear()
                } else {
                    // Kept for later: 4 seconds, then 8, 16 and at most a minute between tries.
                    restUntil = System.currentTimeMillis() + (FIRST_WAIT_MS shl failures.coerceAtMost(4)).coerceAtMost(LONGEST_WAIT_MS)
                    tell = ++failures == TELL_AFTER
                    val rest = waiting.toList()
                    waiting.clear(); waiting.addAll(batch); waiting.addAll(rest)
                }
            }
        }
        if (tell && failure != null) problems.tryEmit(failure)
        if (failure == null) ready.tryEmit(Unit)
        send(0L)
    }

    private suspend fun ask(batch: List<Line>): AskReply {
        val config = config ?: return AskReply.Failed(AskFailure.NO_KEY)
        val prompt = subtitleTranslationPrompt(batch.map { it.text }, batch.first().language)
        val meter = spend.meter
        val reserve = askReserveMicroUsd(config.baseModel, prompt)
        if (!meter.tryReserve(reserve)) return AskReply.Failed(AskFailure.DAILY_LIMIT)
        val response: AskHttpResponse = try {
            transport.send(AskConnectors.answerRequest(config, prompt, schema = subtitleTranslationSchema))
        } catch (_: IOException) {
            return AskReply.Failed(AskFailure.NETWORK)
        }
        meter.add((askReplyCostMicroUsd(config, config.baseModel, response) ?: reserve) - reserve)
        return AskConnectors.parseReply(config, response)
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Access {
        fun subtitleTranslation(): SubtitleTranslation
    }

    companion object {
        const val STORE = "prime_subtitles"
        private const val ENABLED = "translate_with_ai"
        private const val TELL_AFTER = 3
        private const val GIVE_UP_AFTER = 8
        private val FINAL = setOf(
            AskFailure.NO_KEY, AskFailure.BAD_KEY, AskFailure.NO_CREDIT, AskFailure.MODEL_GONE, AskFailure.REGION, AskFailure.DAILY_LIMIT
        )

        fun of(context: Context): SubtitleTranslation =
            EntryPointAccessors.fromApplication(context.applicationContext, Access::class.java).subtitleTranslation()
    }
}
