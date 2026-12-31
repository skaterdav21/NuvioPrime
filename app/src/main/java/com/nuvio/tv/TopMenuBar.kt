package com.nuvio.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.nuvio.tv.launcher.SidebarPageMenuRequest
import com.nuvio.tv.launcher.sidebarCarried
import com.nuvio.tv.ui.components.NuvioTab
import com.nuvio.tv.ui.components.NuvioTabRow
import com.nuvio.tv.ui.components.SidebarPlayingDot
import com.nuvio.tv.ui.components.rowEdgeFade
import com.nuvio.tv.ui.screens.home.HomeTopBarFocus
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.isRtlLayout
import com.nuvio.tv.ui.util.tryRequestFocus

/**
 * The menu across the top (Settings → Sidebar, "Menu Across the Top"): the modern side menu's entries in one row. On Home
 * it is always there, left of the clock and buttons; on other pages it comes down over the page when the menu opens.
 */
internal object HomeTopMenu {
    /** Opens it from Home; null while Home isn't showing or the menu is down the side. */
    var open: (() -> Unit)? by mutableStateOf(null)
    /** The room Home's own buttons take at the end of the row, in pixels. */
    val buttonsPx = mutableIntStateOf(0)

    /** Up from the page into Home's buttons: the menu instead, when it is up there. */
    fun openFromPage(): Boolean = open?.let { it(); true } ?: false
}

@Composable
internal fun BoxScope.TopMenuBar(
    items: List<DrawerItem>,
    selectedRoute: String?,
    /** The remote is on it. */
    open: Boolean,
    /** Home is showing: it stays, dimmed to a heading, while the remote is on the page. */
    resting: Boolean,
    focusEnabled: Boolean,
    progress: State<Float>,
    requesters: Map<String, FocusRequester>,
    onFocusChanged: (Boolean) -> Unit,
    onItemClick: (String) -> Unit,
    /** Down: back to the page. */
    onLeave: () -> Unit,
    /** Past its last entry on Home: to the buttons there. */
    onLeaveToButtons: () -> Unit
) {
    val rest = animateFloatAsState(if (resting) 1f else 0f, label = "topMenuRest") // theme-check: ok: animation debug label
    val shade = NuvioTheme.colors.Background
    val scroll = rememberScrollState()
    val rtl = isRtlLayout()
    var focused by remember { mutableIntStateOf(-1) }
    val homeButtons = with(LocalDensity.current) { HomeTopMenu.buttonsPx.intValue.toDp() }

    fun moveTo(index: Int): Boolean {
        items.getOrNull(index)?.let { requesters[it.route]?.tryRequestFocus() }
        return true
    }

    Box(
        Modifier
            .align(Alignment.TopStart)
            .fillMaxWidth()
            .padding(end = if (HomeTopMenu.open != null) homeButtons else 0.dp) // Home's clock and buttons stay bright
            .height(SHADE_HEIGHT)
            .graphicsLayer {
                alpha = maxOf(progress.value, rest.value * REST_SHADE)
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                if (HomeTopMenu.open == null) return@drawWithContent
                // It runs out before them instead of ending in an edge.
                val ends = listOf(Color.Black, Color.Transparent) // theme-check: ok: a mask, never seen
                val from = size.width - SHADE_END.toPx()
                drawRect(
                    if (rtl) Brush.horizontalGradient(ends, startX = SHADE_END.toPx(), endX = 0f) else Brush.horizontalGradient(ends, startX = from, endX = size.width),
                    blendMode = BlendMode.DstIn
                )
            }
            .background(Brush.verticalGradient(listOf(shade.copy(alpha = 0.96f), shade.copy(alpha = 0.6f), Color.Transparent)))
    )
    NuvioTabRow(
        compact = true,
        modifier = Modifier
            .align(Alignment.TopStart)
            .fillMaxWidth()
            .padding(top = TOP, start = START, end = if (HomeTopMenu.open != null) homeButtons + NuvioTheme.spacing.md else START)
            .graphicsLayer { alpha = maxOf(progress.value, rest.value) }
            .selectableGroup()
            .onFocusChanged { onFocusChanged(it.hasFocus) }
            .onPreviewKeyEvent { event ->
                // A page being moved (hold OK → Move) takes Up and Down itself.
                if (!open || event.type != KeyEventType.KeyDown || SidebarPageMenuRequest.move.carrying != null) return@onPreviewKeyEvent false
                when (event.key) {
                    if (rtl) Key.DirectionRight else Key.DirectionLeft -> moveTo((focused - 1).coerceAtLeast(0))
                    if (rtl) Key.DirectionLeft else Key.DirectionRight ->
                        if (focused < items.lastIndex) moveTo(focused + 1) else { if (HomeTopMenu.open != null) onLeaveToButtons(); true }
                    Key.DirectionDown -> { onLeave(); true }
                    Key.DirectionUp -> true
                    else -> false
                }
            }
            .rowEdgeFade(scroll, room = EDGE)
            .horizontalScroll(scroll)
            .padding(horizontal = EDGE)
    ) {
        items.forEachIndexed { index, item ->
            key(item.route) {
                NuvioTab(
                    text = item.label,
                    selected = item.route == selectedRoute,
                    onClick = { onItemClick(item.route) },
                    onLongClick = SidebarPageMenuRequest.longClickFor(item),
                    restColor = Color.Transparent,
                    compact = true,
                    // Something is recording, or playing in the background.
                    trailing = if (item.badge || item.nowPlaying) ({
                        if (item.badge) Box(Modifier.size(DOT).background(NuvioTheme.colors.Error, CircleShape))
                        else SidebarPlayingDot(visible = true, color = NuvioTheme.palette.secondary, size = DOT)
                    }) else null,
                    modifier = Modifier
                        .focusRequester(requesters.getValue(item.route))
                        .onFocusChanged { if (it.hasFocus) focused = index }
                        .focusProperties { canFocus = focusEnabled }
                        .then(sidebarCarried(item))
                )
            }
        }
    }
}

/** From the menu's last entry to Home's own buttons. */
internal fun focusHomeButtons(): Boolean = HomeTopBarFocus.attached && HomeTopBarFocus.requester.tryRequestFocus()

private val TOP = 28.dp // As Home's buttons (HomeTopBarHeader)
private val START = 36.dp
private val EDGE = 8.dp
private val DOT = 8.dp
private val SHADE_HEIGHT = 116.dp
private val SHADE_END = 160.dp
/** How strong the shade behind the resting row is, so names stay readable over bright artwork. */
private const val REST_SHADE = 0.75f
