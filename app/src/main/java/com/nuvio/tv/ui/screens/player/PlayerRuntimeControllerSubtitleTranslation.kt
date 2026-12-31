@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.nuvio.tv.ui.screens.player

import android.widget.Toast
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.text.CuesWithTiming
import com.nuvio.tv.R
import com.nuvio.tv.core.discover.ask.AskFailure
import com.nuvio.tv.core.subtitles.SubtitleTranslation
import com.nuvio.tv.domain.model.Subtitle
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How far ahead an add-on's subtitle is translated, and how often more of it is asked for. */
private const val AHEAD_US = 180_000_000L
private const val ASK_AGAIN_US = 30_000_000L
private val pictureCodecs = listOf("pgs", "vobsub", "dvd", "dvb", "bitmap")

/** One playback's side of AI subtitle translation (Settings > Playback > Subtitles). ExoPlayer only. */
internal class PlayerSubtitleTranslation(private val controller: PlayerRuntimeController) : SubtitleLines {
    val service = SubtitleTranslation.of(controller.context)
    val redraw = SubtitleRedraw()
    val tap = SubtitleTextTap { language, text -> if (shows(language)) want(listOf(text), now = false) }
    /** The language of the video's own track on screen. */
    @Volatile var trackLanguage: String? = null
    @Volatile var trackShown = false
    /** How far the add-on's subtitle has been asked for, and which one. */
    var askedUntilUs = -1L
    var askedFor: List<CuesWithTiming>? = null

    /** The language to translate into: the preferred subtitle language. */
    fun target(): String? {
        if (!service.active || controller.isUsingMpvEngine()) return null
        return controller.subtitleLanguageTargets().firstOrNull()?.takeIf { it.isNotBlank() && it != "forced" }
    }

    fun needed(language: String?): Boolean {
        val target = target() ?: return false
        return language.isNullOrBlank() || !PlayerSubtitleUtils.matchesLanguageCode(language, target)
    }

    private fun shows(language: String?) = trackShown && language == trackLanguage && translating()

    override fun translating() = !controller.isSidecarAddonSubtitleActive() && needed(trackLanguage)
    override fun known(text: String) = target()?.let { service.known(text, it) }
    override fun want(texts: List<String>, now: Boolean) {
        target()?.let { service.want(texts, it, now) }
    }
}

internal fun PlayerRuntimeController.watchSubtitleTranslation() {
    scope.launch {
        subtitleTranslation.service.ready.collect {
            subtitleTranslation.redraw.now()
            lastSidecarCueSignature = null // the add-on's subtitle draws again on its next tick
        }
    }
    scope.launch {
        subtitleTranslation.service.problems.collect { problem ->
            val words = when (problem) {
                AskFailure.BAD_KEY, AskFailure.NO_KEY -> R.string.subtitle_translation_problem_key
                AskFailure.NO_CREDIT -> R.string.subtitle_translation_problem_credit
                AskFailure.DAILY_LIMIT -> R.string.subtitle_translation_problem_limit
                else -> R.string.subtitle_translation_problem_service
            }
            Toast.makeText(context, context.getString(words), Toast.LENGTH_LONG).show()
        }
    }
}

/** libass draws subtitles past the text pipeline, so it stays off while translation is on. */
internal fun PlayerRuntimeController.libassAllowed(wanted: Boolean): Boolean = wanted && !subtitleTranslation.service.active

internal fun PlayerRuntimeController.subtitleTranslationExtractors(factory: ExtractorsFactory): ExtractorsFactory {
    subtitleTranslation.tap.clear()
    subtitleTranslation.trackShown = false
    subtitleTranslation.service.startVideo()
    return if (subtitleTranslation.service.active) subtitleTranslation.tap.wrap(factory) else factory
}

/** Another of the video's own tracks may be on screen: what was already read of it is translated first. */
internal fun PlayerRuntimeController.onTracksForTranslation(tracks: Tracks) {
    val track = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.isSelected }
        ?.let { group -> (0 until group.length).firstOrNull(group::isTrackSelected)?.let(group::getTrackFormat) }
    val same = subtitleTranslation.trackShown == (track != null) && subtitleTranslation.trackLanguage == track?.language
    subtitleTranslation.trackShown = track != null
    subtitleTranslation.trackLanguage = track?.language
    if (track == null || same) return
    if (subtitleTranslation.translating()) subtitleTranslation.want(subtitleTranslation.tap.lines(track.language), now = false)
    subtitleTranslation.redraw.now()
}

/** The text of [cues] as it will be on screen, which is what gets translated. */
private fun PlayerRuntimeController.shownTexts(cues: List<Cue>): List<String> {
    val clean = cues.map { SubtitleMojibakeSanitizer.sanitizeCue(it) }
    val kept = if (currentPlayerSettingsForReport.subtitleStyle.stripSdh) SubtitleSdhFilter.filterCues(clean) else clean
    return PlayerSubtitleUtils.mergeOverlappingCues(kept).mapNotNull { cue ->
        cue.text?.toString()?.takeIf { cue.bitmap == null && it.isNotBlank() }
    }
}

/** An add-on's subtitle is there whole: the next few minutes from [positionUs] are asked for as it plays. */
internal fun PlayerRuntimeController.translateSidecarAhead(cues: List<CuesWithTiming>, positionUs: Long) {
    val translation = subtitleTranslation
    if (!translation.needed(_uiState.value.selectedAddonSubtitle?.lang)) return
    val ahead = translation.askedUntilUs - positionUs
    if (translation.askedFor === cues && ahead in (AHEAD_US - ASK_AGAIN_US)..AHEAD_US) return
    translation.askedFor = cues
    translation.askedUntilUs = positionUs + AHEAD_US
    val next = cues.filter { it.endTimeUs >= positionUs && it.startTimeUs <= positionUs + AHEAD_US }.sortedBy { it.startTimeUs }
    translation.want(next.flatMap { shownTexts(it.cues) }, now = false)
}

/** [cues] of an add-on's subtitle with the translations that are there; a line without one is shown as it is. */
internal fun PlayerRuntimeController.translatedSidecar(cues: List<Cue>): List<Cue> {
    val translation = subtitleTranslation
    if (!translation.needed(_uiState.value.selectedAddonSubtitle?.lang)) return cues
    val missing = mutableListOf<String>()
    val shown = cues.map { cue ->
        val text = cue.text?.toString()?.takeIf { cue.bitmap == null && it.isNotBlank() } ?: return@map cue
        val known = translation.known(text)
        if (known == null) cue.also { missing += text } else PlayerSubtitleRtlFix.fixCueText(cue.buildUpon().setText(known).build())
    }
    if (missing.isNotEmpty()) translation.want(missing, now = true)
    return shown
}

/** English first, since it translates best, then the language spoken, then any. */
internal fun <T> subtitleToTranslate(options: List<T>, spoken: String?, language: (T) -> String?): T? =
    options.firstOrNull { PlayerSubtitleUtils.matchesLanguageCode(language(it), "en") }
        ?: spoken?.takeIf { it.isNotBlank() && it != "und" }?.let { wanted -> options.firstOrNull { PlayerSubtitleUtils.matchesLanguageCode(language(it), wanted) } }
        ?: options.firstOrNull()

/**
 * No subtitle in a preferred language, from the video or an add-on: with translation on, one in another language is
 * shown translated. Not when the film is already spoken in the preferred language.
 */
internal fun PlayerRuntimeController.pickSubtitleToTranslate(): Boolean {
    val target = subtitleTranslation.target() ?: return false
    val state = _uiState.value
    if (state.isLoadingAddonSubtitles || state.selectedAddonSubtitle != null) return false
    val spoken = selectedAudioTrackForSubtitleMatching(state)?.language
    if (PlayerSubtitleUtils.matchesLanguageCode(spoken, target)) return false
    val tracks = state.subtitleTracks.withIndex().filter { (_, track) ->
        !track.isForced && pictureCodecs.none { track.codec.orEmpty().lowercase().contains(it) }
    }
    val track = subtitleToTranslate(tracks, spoken) { it.value.language }
    if (track != null) {
        autoSubtitleSelected = true
        if (state.selectedSubtitleTrackIndex != track.index) {
            selectSubtitleTrack(track.index)
            _uiState.update { it.copy(selectedSubtitleTrackIndex = track.index, selectedAddonSubtitle = null) }
        }
        return true
    }
    val addon: Subtitle = subtitleToTranslate(state.addonSubtitles.filterNot(::addonSubtitleIsForced), spoken) { it.lang } ?: return false
    autoSubtitleSelected = true
    selectAddonSubtitle(addon)
    maybeRunAutomaticSubtitleSync(addon) // AutoSync hook
    return true
}
