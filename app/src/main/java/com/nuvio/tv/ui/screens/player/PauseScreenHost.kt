package com.nuvio.tv.ui.screens.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.delay

/** How long the pause screen takes to fade out. */
private const val PAUSE_FADE_MS = 250L

/** The pause screen and its X-Ray over the film. [playerFocus] gets the remote back when X-Ray closes. */
@Composable
internal fun PauseScreenHost(
    viewModel: PlayerViewModel,
    uiState: PlayerUiState,
    visible: Boolean,
    xRay: PauseXRay,
    playerFocus: FocusRequester,
    modifier: Modifier = Modifier
) {
    val extras by viewModel.pauseScreenExtras.collectAsState()
    val xRayUp = xRay.open && uiState.showPauseOverlay
    LaunchedEffect(xRayUp) {
        if (!xRayUp && !uiState.showControls) runCatching { playerFocus.requestFocus() }
    }
    LaunchedEffect(uiState.showPauseOverlay) {
        if (uiState.showPauseOverlay || !xRay.open) return@LaunchedEffect
        delay(PAUSE_FADE_MS) // Closed once it has faded, so the pause screen doesn't flash up behind it.
        xRay.close()
    }
    PauseOverlay(
        visible = visible,
        onClose = { viewModel.onEvent(PlayerEvent.OnDismissPauseOverlay) },
        title = uiState.title,
        logo = uiState.logo,
        episodeTitle = uiState.currentEpisodeTitle,
        season = uiState.shownEpisode.first,
        episode = uiState.shownEpisode.second,
        year = uiState.releaseYear,
        type = uiState.contentType,
        description = uiState.description,
        cast = uiState.castMembers,
        extras = extras,
        timeline = viewModel.playbackTimeline,
        showClock = !uiState.isLive,
        xRay = xRay,
        chapters = uiState.chapters,
        onSeekTo = { position ->
            viewModel.onEvent(PlayerEvent.OnSeekTo(position))
            viewModel.onEvent(PlayerEvent.OnSetPlaybackPaused(paused = false))
        },
        loadPerson = viewModel::xRayPerson,
        modifier = modifier
    )
}
