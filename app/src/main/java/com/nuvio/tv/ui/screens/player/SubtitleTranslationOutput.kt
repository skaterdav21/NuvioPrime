@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.nuvio.tv.ui.screens.player

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SniffFailure
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.text.CueDecoder
import java.io.EOFException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.max

// AI subtitle translation for the video's own text tracks, from Nuvio TV Enhanced (Hossam-Ali).

/** How long a line whose translation is on its way is held back before its original is shown. */
private const val HOLD_MS = 1_500L

/** What the translated text output needs to know: a line's translation, and whether to translate now. */
internal interface SubtitleLines {
    /** Whether the subtitle on screen is one to translate. */
    fun translating(): Boolean
    fun known(text: String): String?
    fun want(texts: List<String>, now: Boolean)
}

/** Lets the player redraw its text outputs once new translations are there. */
internal class SubtitleRedraw {
    private val outputs = CopyOnWriteArrayList<() -> Unit>()

    fun set(redraw: () -> Unit) {
        outputs.clear() // one player at a time
        outputs += redraw
    }

    fun now() = outputs.forEach { it() }
}

/** Swaps translations into cues before the rest of the subtitle work, which then sees the translated text. */
internal class TranslatingTextOutput(
    private val delegate: TextOutput,
    private val lines: SubtitleLines,
    redraw: SubtitleRedraw,
    looper: Looper
) : TextOutput {
    private val handler = Handler(looper)
    private var last: CueGroup? = null
    private var late = false
    private val showOriginal = Runnable {
        late = true
        last?.let(::show)
    }

    init {
        redraw.set { handler.post { last?.let(::show) } }
    }

    override fun onCues(cueGroup: CueGroup) {
        last = cueGroup
        late = false
        show(cueGroup)
    }

    @Deprecated("Uses the deprecated Media3 callback for text outputs.")
    override fun onCues(cues: List<Cue>) {
        @Suppress("DEPRECATION")
        delegate.onCues(translated(cues, hold = false))
    }

    private fun show(group: CueGroup) {
        delegate.onCues(CueGroup(translated(group.cues, hold = !late), group.presentationTimeUs))
    }

    private fun translated(cues: List<Cue>, hold: Boolean): List<Cue> {
        handler.removeCallbacks(showOriginal)
        if (!lines.translating()) return cues
        val missing = mutableListOf<String>()
        val shown = cues.mapNotNull { cue ->
            val text = cue.text?.toString()?.takeIf { cue.bitmap == null && it.isNotBlank() } ?: return@mapNotNull cue
            val translation = lines.known(text)
            if (translation != null) return@mapNotNull cue.buildUpon().setText(translation).build()
            missing += text
            cue.takeUnless { hold }
        }
        if (missing.isNotEmpty()) {
            lines.want(missing, now = true)
            if (hold) handler.postDelayed(showOriginal, HOLD_MS)
        }
        return shown
    }
}

/**
 * Reads the video's own subtitle text while it buffers, so lines are translated before they are shown. What Media3
 * gets is unchanged. Lines are kept per track, for when a track is picked later.
 */
internal class SubtitleTextTap(private val onLine: (language: String?, text: String) -> Unit) {
    private class Track(val language: String?) { val lines = ArrayDeque<String>() }

    private val tracks = HashMap<Int, Track>()

    fun clear() = synchronized(tracks) { tracks.clear() }

    /** The lines read so far of the tracks in [language]. */
    fun lines(language: String?): List<String> =
        synchronized(tracks) { tracks.values.filter { it.language == language }.flatMap { it.lines.toList() } }

    fun read(track: Int, language: String?, text: String) {
        synchronized(tracks) {
            val kept = tracks[track]?.takeIf { it.language == language } ?: Track(language).also { tracks[track] = it }
            kept.lines.addLast(text)
            if (kept.lines.size > KEPT) kept.lines.removeFirst()
        }
        onLine(language, text)
    }

    fun wrap(factory: ExtractorsFactory): ExtractorsFactory = object : ExtractorsFactory {
        override fun createExtractors(): Array<Extractor> = wrapped(factory.createExtractors())
        override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
            wrapped(factory.createExtractors(uri, responseHeaders))

        private fun wrapped(all: Array<Extractor>): Array<Extractor> =
            Array(all.size) { TextTapExtractor(all[it], this@SubtitleTextTap) }
    }

    private companion object {
        const val KEPT = 400
    }
}

private class TextTapExtractor(private val inner: Extractor, private val tap: SubtitleTextTap) : RewrappableExtractor {
    override val wrappedExtractor: Extractor get() = inner
    override fun rewrap(inner: Extractor): Extractor = TextTapExtractor(inner, tap)
    override fun sniff(input: ExtractorInput) = inner.sniff(input)
    override fun getSniffFailureDetails(): List<SniffFailure> = inner.getSniffFailureDetails()
    override fun init(output: ExtractorOutput) = inner.init(TextTapOutput(output, tap))
    override fun read(input: ExtractorInput, seekPosition: PositionHolder) = inner.read(input, seekPosition)
    override fun seek(position: Long, timeUs: Long) = inner.seek(position, timeUs)
    override fun release() = inner.release()
    override fun getUnderlyingImplementation(): Extractor = inner.getUnderlyingImplementation()
}

private class TextTapOutput(private val inner: ExtractorOutput, private val tap: SubtitleTextTap) : ExtractorOutput {
    private val text = HashMap<Int, TrackOutput>()

    override fun track(id: Int, type: Int): TrackOutput {
        val output = inner.track(id, type)
        return if (type == C.TRACK_TYPE_TEXT) text.getOrPut(id) { TextTapTrack(output, id, tap) } else output
    }

    override fun endTracks() = inner.endTracks()
    override fun seekMap(seekMap: SeekMap) = inner.seekMap(seekMap)
}

/** Copies a text track's samples on their way through and decodes the ones Media3 has already parsed into cues. */
private class TextTapTrack(private val inner: TrackOutput, private val id: Int, private val tap: SubtitleTextTap) : TrackOutput {
    private val decoder = CueDecoder()
    private var format: Format? = null
    private var held = ByteArray(0)
    private var start = 0
    private var end = 0

    override fun durationUs(durationUs: Long) = inner.durationUs(durationUs)

    override fun format(format: Format) {
        this.format = format
        inner.format(format)
    }

    override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
        if (sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN) return inner.sampleData(input, length, allowEndOfInput, sampleDataPart)
        val bytes = ByteArray(length)
        val read = input.read(bytes, 0, length)
        if (read == C.RESULT_END_OF_INPUT) return if (allowEndOfInput) C.RESULT_END_OF_INPUT else throw EOFException()
        if (read > 0) {
            keep(bytes, 0, read)
            inner.sampleData(ParsableByteArray(bytes, read), read, sampleDataPart)
        }
        return read
    }

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
        if (sampleDataPart == TrackOutput.SAMPLE_DATA_PART_MAIN) keep(data.data, data.position, length)
        inner.sampleData(data, length, sampleDataPart)
    }

    override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
        look(timeUs, size, offset)
        inner.sampleMetadata(timeUs, flags, size, offset, cryptoData)
        start = (end - offset).coerceIn(start, end)
        if (start == end) {
            start = 0
            end = 0
        }
    }

    private fun look(timeUs: Long, size: Int, offset: Int) {
        val format = format ?: return
        if (size <= 0 || format.sampleMimeType != MimeTypes.APPLICATION_MEDIA3_CUES) return
        val from = end - offset - size
        if (from < start || from + size > end) return
        val cues = runCatching { decoder.decode(timeUs, held, from, size) }.getOrNull()?.cues ?: return
        cues.forEach { cue -> cue.text?.toString()?.takeIf { it.isNotBlank() }?.let { tap.read(id, format.language, it) } }
    }

    private fun keep(data: ByteArray, offset: Int, length: Int) {
        if (length <= 0) return
        if (format?.sampleMimeType != MimeTypes.APPLICATION_MEDIA3_CUES) return // pictures (PGS) are not read
        val kept = end - start
        if (held.size - end < length) {
            held.copyInto(held, 0, start, end)
            start = 0
            end = kept
            if (held.size < kept + length) held = held.copyOf(max(kept + length, max(held.size * 2, 256)))
        }
        data.copyInto(held, end, offset, offset + length)
        end += length
    }
}
