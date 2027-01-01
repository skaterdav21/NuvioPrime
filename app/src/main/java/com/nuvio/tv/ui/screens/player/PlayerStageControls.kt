package com.nuvio.tv.ui.screens.player

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.StreamBadge
import com.nuvio.tv.ui.components.NUVIO_TAB_LIFT_ROOM
import com.nuvio.tv.ui.components.NuvioMenuDialog
import com.nuvio.tv.ui.components.NuvioMenuRow
import com.nuvio.tv.ui.components.NuvioPlayerCard
import com.nuvio.tv.ui.components.PlayerCardRing
import com.nuvio.tv.ui.components.rowEdgeFade
import com.nuvio.tv.ui.components.skinNavContent
import com.nuvio.tv.ui.components.skinNavFill
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.localizeEpisodeTitle

/** A named button of the big controls, or a row of their More menu (which shows no icon). */
@Immutable
internal data class StageAction(
    val label: String,
    val icon: ImageVector,
    val painter: Painter? = null,
    /** In use: a watch party is on. */
    val on: Boolean = false,
    val enabled: Boolean = true,
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit
)

private val PLAY_SIZE = 72.dp
private val SKIP_SIZE = 56.dp

/**
 * The film player's big controls, laid out like Netflix's: the title on top, Play between the two skips in the middle,
 * and the seek bar over a row of named buttons. What doesn't fit there is under More. Any row's Up and Down go to the
 * next one; Up from the middle goes to [upTarget] (Skip Intro, the next episode), or hides the controls.
 */
@Composable
internal fun PlayerStageControls(
    uiState: PlayerUiState,
    viewModel: PlayerViewModel,
    badges: List<StreamBadge>,
    live: Boolean,
    actions: List<StageAction>,
    more: List<StageAction>,
    playPauseFocusRequester: FocusRequester,
    progressBarFocusRequester: FocusRequester,
    upTarget: FocusRequester?,
    onPlayPause: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onToggleMore: () -> Unit,
    onResetHideTimer: () -> Unit,
    onHideControls: () -> Unit,
    /** How much of the bottom of the screen is taken, in pixels. */
    onClearance: (Float) -> Unit
) {
    val actionsFocus = remember { FocusRequester() }
    Box(modifier = Modifier.fillMaxSize().background(stageShade)) {
        StageTitle(
            uiState, badges,
            Modifier.align(Alignment.TopStart).fillMaxWidth(0.72f).padding(start = NuvioTheme.spacing.huge, top = NuvioTheme.spacing.xxl)
        )
        StageTransport(
            uiState, live, playPauseFocusRequester, onPlayPause, onSeekBackward, onSeekForward, onResetHideTimer,
            Modifier.align(Alignment.Center).upDown(
                up = { if (upTarget == null) onHideControls() else runCatching { upTarget.requestFocus() } },
                down = { runCatching { (if (live) actionsFocus else progressBarFocusRequester).requestFocus() } }
            )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onGloballyPositioned { area ->
                    val screen = area.findRootCoordinates().size.height
                    if (screen > 0) onClearance((screen - area.boundsInRoot().top).coerceAtLeast(0f))
                }
                .padding(horizontal = NuvioTheme.spacing.huge, vertical = NuvioTheme.spacing.xl)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.lg),
                verticalAlignment = Alignment.Bottom
            ) {
                if (live) {
                    PlayerControlsTimeTextHost(viewModel)
                } else {
                    Column(modifier = Modifier.weight(1f).padding(bottom = NuvioTheme.spacing.xs)) {
                        PlayerControlsProgressBarHost(
                            viewModel = viewModel,
                            chapters = uiState.chapters,
                            showChapterTitle = uiState.showChapterTitle,
                            focusRequester = progressBarFocusRequester,
                            upFocusRequester = playPauseFocusRequester,
                            downFocusRequester = actionsFocus,
                            onFocused = onResetHideTimer,
                            onClick = onPlayPause
                        )
                    }
                    StageTimeLeft(viewModel)
                }
            }
            Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))
            val moreAction = StageAction(stringResource(R.string.player_stage_more), Icons.Default.MoreHoriz, onClick = onToggleMore)
            StageActionRow(
                actions + moreAction, actionsFocus, onResetHideTimer,
                Modifier.upDown(
                    up = { runCatching { (if (live) playPauseFocusRequester else progressBarFocusRequester).requestFocus() } },
                    down = onHideControls
                )
            )
        }
    }
    if (uiState.showMoreDialog) {
        NuvioMenuDialog(title = stringResource(R.string.player_stage_more), onDismiss = onToggleMore, suppressFirstKeyUp = false) {
            more.forEach { action ->
                NuvioMenuRow(label = action.label, enabled = action.enabled, onClick = {
                    onToggleMore()
                    action.onClick()
                })
            }
        }
    }
}

/** Dark at the top and the bottom, and a little everywhere: white text over any picture. */
private val stageShade = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.75f), // theme-check: ok: dark scrim over video
    0.3f to Color.Black.copy(alpha = 0.35f), // theme-check: ok: dark scrim over video
    0.6f to Color.Black.copy(alpha = 0.35f), // theme-check: ok: dark scrim over video
    1f to Color.Black.copy(alpha = 0.85f) // theme-check: ok: dark scrim over video
)

/** Where Up and Down go from anything inside; null leaves that key alone. */
internal fun Modifier.upDown(up: () -> Unit, down: (() -> Unit)?): Modifier = onPreviewKeyEvent { event ->
    val key = event.nativeKeyEvent
    if (key.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
    when (key.keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> up()
        KeyEvent.KEYCODE_DPAD_DOWN -> if (down == null) return@onPreviewKeyEvent false else down()
        else -> return@onPreviewKeyEvent false
    }
    true
}

@Composable
private fun StageTitle(uiState: PlayerUiState, badges: List<StreamBadge>, modifier: Modifier) {
    val (season, episode) = uiState.shownEpisode
    Column(modifier = modifier) {
        Text(
            text = if (season != null && episode != null) uiState.contentName ?: uiState.title else uiState.title,
            style = MaterialTheme.typography.headlineMedium,
            color = NuvioTheme.colors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val line = if (season != null && episode != null) {
            val name = uiState.currentEpisodeTitle?.takeIf { it.isNotBlank() }?.localizeEpisodeTitle(LocalContext.current)
            listOfNotNull(stringResource(R.string.season_episode_format, season, episode), name).joinToString("  ")
        } else {
            uiState.releaseYear.orEmpty()
        }
        if (line.isNotBlank()) {
            Text(
                text = line,
                style = MaterialTheme.typography.titleMedium,
                color = NuvioTheme.colors.TextPrimary.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badges.isNotEmpty()) PlayerBadges(badges = badges, modifier = Modifier.padding(top = NuvioTheme.spacing.sm))
    }
}

@Composable
private fun StageTransport(
    uiState: PlayerUiState,
    live: Boolean,
    playPauseFocusRequester: FocusRequester,
    onPlayPause: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier
) {
    val step = (PlayerScrubRates.STEP_SHORT_MS / 1000).toInt()
    val canPause = uiState.isPlaying || uiState.isExoBufferingWithPlayIntent
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xxxl),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!live) ControlButton(
            icon = Icons.Default.Replay10,
            contentDescription = stringResource(R.string.player_stage_back, step),
            onClick = onSeekBackward,
            onFocused = onFocused,
            size = SKIP_SIZE
        )
        ControlButton(
            icon = if (canPause) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = stringResource(if (canPause) R.string.cd_pause else R.string.cd_play),
            onClick = onPlayPause,
            focusRequester = playPauseFocusRequester,
            onFocused = onFocused,
            size = PLAY_SIZE
        )
        if (!live) ControlButton(
            icon = Icons.Default.Forward10,
            contentDescription = stringResource(R.string.player_stage_forward, step),
            onClick = onSeekForward,
            onFocused = onFocused,
            size = SKIP_SIZE
        )
    }
}

/** What is left of the film, at the end of the seek bar. */
@Composable
private fun StageTimeLeft(viewModel: PlayerViewModel) {
    val timeline by viewModel.playbackTimeline.collectAsState()
    if (timeline.duration <= 0) return
    Text(
        text = stringResource(R.string.player_stage_remaining, formatTime((timeline.duration - timeline.currentPosition).coerceAtLeast(0L))),
        style = MaterialTheme.typography.bodyMedium,
        color = NuvioTheme.colors.TextPrimary
    )
}

@Composable
private fun StageActionRow(actions: List<StageAction>, firstFocus: FocusRequester, onFocused: () -> Unit, modifier: Modifier) {
    val scroll = rememberScrollState()
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier.rowEdgeFade(scroll).horizontalScroll(scroll).padding(horizontal = NUVIO_TAB_LIFT_ROOM),
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
        ) {
            actions.forEachIndexed { index, action ->
                StageButton(action, onFocused, if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
            }
        }
    }
}

@Composable
private fun StageButton(action: StageAction, onFocused: () -> Unit, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val content = when {
        focused -> skinNavContent(true, NuvioTheme.colors.Background)
        action.on -> NuvioTheme.colors.Secondary
        else -> NuvioTheme.colors.TextPrimary
    }
    NuvioPlayerCard(
        onClick = action.onClick,
        onLongClick = action.onLongClick,
        modifier = modifier.onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) onFocused()
        },
        themeFocusFill = skinNavFill(true, NuvioTheme.colors.TextPrimary),
        ring = PlayerCardRing.NONE
    ) {
        Row(
            modifier = Modifier.padding(horizontal = NuvioTheme.spacing.md, vertical = NuvioTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = action.painter ?: rememberVectorPainter(action.icon),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(22.dp)
            )
            Text(action.label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
        }
    }
}
