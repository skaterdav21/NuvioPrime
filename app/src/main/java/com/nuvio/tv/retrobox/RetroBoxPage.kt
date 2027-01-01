package com.nuvio.tv.retrobox

import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.qr.QrCodeGenerator
import com.nuvio.tv.mobile.mobileTap
import com.nuvio.tv.ui.components.NuvioActionButton
import com.nuvio.tv.ui.components.NuvioMenuDialog
import com.nuvio.tv.ui.components.NuvioMenuRow
import com.nuvio.tv.ui.components.pageBackground
import com.nuvio.tv.ui.components.skinCard
import com.nuvio.tv.ui.screens.collection.NuvioTextField
import com.nuvio.tv.ui.theme.NuvioTheme

/** The picture from RetroBox's one player (the page's preview and the full-screen player both show it). */
@Composable
internal fun RetroVideo(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK) // theme-check: ok: video letterbox is black
                keepScreenOn = true
                player = RetroBoxSession.player
            }
        },
        onRelease = { it.player = null }
    )
}

/**
 * RetroBox in the side menu: PlayBox's retro channels with a cable-style guide and the channel playing at
 * the top. OK on something airing watches it full screen ([onFullScreen]). Not paired yet: the setup.
 */
@Composable
fun RetroBoxPage(onFullScreen: () -> Unit) {
    val context = LocalContext.current
    RetroBoxSession.init(context)
    Box(Modifier.fillMaxSize().pageBackground()) {
        if (RetroBoxSession.link == null) RetroBoxSetup() else RetroBoxGuidePage(onFullScreen)
    }
}

@Composable
private fun RetroBoxGuidePage(onFullScreen: () -> Unit) {
    val s = RetroBoxSession
    val context = LocalContext.current
    val now = rememberRetroNow()
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(false) }
    LaunchedEffect(s.link) {
        s.start()
        runCatching { focus.requestFocus() }
        while (true) {   // the guide moves on by itself
            kotlinx.coroutines.delay(5 * 60_000)
            s.loadGuide()
        }
    }
    DisposableEffect(Unit) {
        s.enter()
        onDispose { s.leave() }
    }
    fun full() = onFullScreen()
    Column(Modifier.fillMaxSize().padding(NuvioTheme.spacing.xl)) {
        Row(Modifier.fillMaxWidth().height(230.dp)) {
            Box(Modifier.fillMaxHeight().aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(NuvioTheme.radii.md))
                .skinCard(RoundedCornerShape(NuvioTheme.radii.md), NuvioTheme.colors.BackgroundCard)) {
                RetroVideo(Modifier.fillMaxSize())
                RetroVideoOverlay(compact = true)
            }
            Spacer(Modifier.width(NuvioTheme.spacing.xl))
            Column(Modifier.weight(1f)) {
                val sel = s.guideSelected()
                val p = sel?.second
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.retrobox_title), style = NuvioTheme.textStyles.sectionTitle,
                        color = NuvioTheme.colors.TextSecondary, modifier = Modifier.weight(1f))
                    Text(retroTime(context, now / 1000.0), style = NuvioTheme.textStyles.sectionTitle,
                        color = NuvioTheme.colors.TextPrimary)
                }
                Spacer(Modifier.height(NuvioTheme.spacing.sm))
                Text(p?.title ?: sel?.first?.name.orEmpty(), style = NuvioTheme.textStyles.headline,
                    color = NuvioTheme.colors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sel != null && p != null) {
                    Text("${sel.first.num} ${sel.first.name}  ·  ${p.metaLine(context)}", style = NuvioTheme.textStyles.metadata,
                        color = NuvioTheme.colors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.overview, style = NuvioTheme.textStyles.body, color = NuvioTheme.colors.TextSecondary,
                        maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = NuvioTheme.spacing.sm))
                }
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.retrobox_hint_page), style = NuvioTheme.textStyles.badge,
                    color = NuvioTheme.colors.TextTertiary)
            }
        }
        Spacer(Modifier.height(NuvioTheme.spacing.lg))
        Box(
            Modifier.fillMaxSize()
                .focusRequester(focus)
                .onFocusChanged { focused = it.hasFocus }
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionUp -> s.guideMove(-1, 0)
                        Key.DirectionDown -> s.guideMove(1, 0)
                        Key.DirectionLeft -> s.guideMove(0, -1)   // false at the start: on to the side menu
                        Key.DirectionRight -> s.guideMove(0, 1)
                        Key.ChannelUp -> { s.flip(1); true }
                        Key.ChannelDown -> { s.flip(-1); true }
                        Key.Menu -> { options = true; true }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            if (s.guideOk()) full() else s.guideSelected()?.let { (ch, p) ->
                                if (p != null) Toast.makeText(context, context.getString(R.string.retrobox_starts_later,
                                    p.title, retroTime(context, p.start)), Toast.LENGTH_SHORT).show()
                                else s.goTo(ch.slug)
                            }
                            true
                        }
                        else -> false
                    }
                }
                .focusable()
                .mobileTap(onClick = { if (s.guideOk()) full() }, onLongPress = { options = true })
        ) {
            RetroGuideGrid(focused, now)
        }
    }
    if (options) {
        NuvioMenuDialog(title = stringResource(R.string.retrobox_options), onDismiss = { options = false }) {
            NuvioMenuRow(stringResource(R.string.retrobox_refresh), onClick = {
                options = false
                s.forgetLineupAndRestart()
            })
            NuvioMenuRow(stringResource(R.string.retrobox_change_link), onClick = {
                options = false
                s.forgetLink()
            })
        }
    }
}

/** Not paired yet: scan with a phone and paste the link, or type it. */
@Composable
private fun RetroBoxSetup() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pair = remember { RetroBoxPhonePair(context) { RetroBoxSession.setLink(it) } }
    DisposableEffect(Unit) {
        pair.start(scope)
        onDispose { pair.stop() }
    }
    val addr = remember { pair.address() }
    var typed by remember { mutableStateOf("") }
    Row(
        Modifier.fillMaxSize().padding(NuvioTheme.spacing.xxl),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xxl)
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.retrobox_title), style = NuvioTheme.textStyles.display, color = NuvioTheme.colors.TextPrimary)
            Text(stringResource(R.string.retrobox_tagline), style = NuvioTheme.textStyles.body, color = NuvioTheme.colors.TextSecondary)
            Spacer(Modifier.height(NuvioTheme.spacing.xl))
            Text(stringResource(R.string.retrobox_setup_step_1), style = NuvioTheme.textStyles.body, color = NuvioTheme.colors.TextPrimary)
            Text(stringResource(R.string.retrobox_setup_step_2), style = NuvioTheme.textStyles.body, color = NuvioTheme.colors.TextPrimary)
            Spacer(Modifier.height(NuvioTheme.spacing.lg))
            Text(stringResource(R.string.retrobox_setup_or_type), style = NuvioTheme.textStyles.metadata,
                color = NuvioTheme.colors.TextSecondary)
            Spacer(Modifier.height(NuvioTheme.spacing.sm))
            NuvioTextField(value = typed, onValueChange = { typed = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(R.string.retrobox_setup_placeholder))
            Spacer(Modifier.height(NuvioTheme.spacing.md))
            NuvioActionButton(stringResource(R.string.retrobox_setup_connect), { RetroBoxSession.setLink(typed) })
            RetroBoxSession.linkError?.let {
                Text(statusText(context, it), style = NuvioTheme.textStyles.body, color = NuvioTheme.colors.ErrorSoft,
                    modifier = Modifier.padding(top = NuvioTheme.spacing.md))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (addr != null) {
                val bmp = remember(addr) { QrCodeGenerator.generate(addr).asImageBitmap() }
                Image(bmp, stringResource(R.string.retrobox_pair_code), Modifier.size(280.dp))
                Spacer(Modifier.height(NuvioTheme.spacing.md))
                Text(addr, style = NuvioTheme.textStyles.sectionTitle, color = NuvioTheme.colors.TextPrimary)
            } else {
                Text(stringResource(R.string.retrobox_setup_no_network), style = NuvioTheme.textStyles.body,
                    color = NuvioTheme.colors.TextSecondary)
            }
        }
    }
}
