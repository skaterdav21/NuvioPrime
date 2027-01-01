package com.nuvio.tv.retrobox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.skinCard
import com.nuvio.tv.ui.theme.NuvioTheme

/** The RetroBox grid: channels down the side, two hours across, the selected cell lit while [focused]. */
@Composable
internal fun RetroGuideGrid(focused: Boolean, nowMs: Long, modifier: Modifier = Modifier) {
    val s = RetroBoxSession
    val now = nowMs / 1000.0
    val context = LocalContext.current
    if (s.guide.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.retrobox_guide_loading), style = NuvioTheme.textStyles.body,
                color = NuvioTheme.colors.TextSecondary)
        }
        return
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val chCol = 210.dp
        val lineW = maxWidth - chCol
        val perSec: Dp = lineW / RetroBoxSession.WINDOW_SECONDS.toFloat()
        val rowH = 56.dp
        val headH = 30.dp
        val visible = ((maxHeight - headH) / rowH).toInt().coerceAtLeast(2)
        Column {
            Row(Modifier.height(headH)) {
                Box(Modifier.width(chCol))
                Box(Modifier.width(lineW).fillMaxHeight()) {
                    for (i in 0 until 4) {
                        Text(retroTime(context, s.guideStart + i * 1800), style = NuvioTheme.textStyles.metadata,
                            color = NuvioTheme.colors.TextSecondary,
                            modifier = Modifier.offset(x = perSec * (i * 1800f)).padding(start = NuvioTheme.spacing.sm))
                    }
                    if (now >= s.guideStart && now < s.guideStart + RetroBoxSession.WINDOW_SECONDS) {
                        Box(Modifier.offset(x = perSec * (now - s.guideStart).toFloat()).width(NuvioTheme.spacing.xxs)
                            .fillMaxHeight().background(NuvioTheme.colors.Error))
                    }
                }
            }
            val first = (s.guideRow - visible / 2).coerceIn(0, (s.guide.size - visible).coerceAtLeast(0))
            s.guide.drop(first).take(visible).forEachIndexed { i, ch ->
                GuideRow(ch, focused && first + i == s.guideRow, ch.slug == s.current?.slug, chCol, lineW, perSec, rowH, now)
            }
        }
    }
}

@Composable
private fun GuideRow(
    ch: RbChannel, selected: Boolean, tuned: Boolean, chCol: Dp, lineW: Dp, perSec: Dp, rowH: Dp, now: Double
) {
    val s = RetroBoxSession
    val shape = RoundedCornerShape(NuvioTheme.radii.sm)
    val lit = NuvioTheme.colors.TextPrimary
    val litText = NuvioTheme.colors.Background
    Row(Modifier.height(rowH).padding(vertical = NuvioTheme.spacing.xxs)) {
        Row(
            Modifier.width(chCol).fillMaxHeight().padding(end = NuvioTheme.spacing.xs).skinCard(shape, if (selected) lit else NuvioTheme.colors.BackgroundCard).padding(horizontal = NuvioTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(ch.num.toString(), style = NuvioTheme.textStyles.cardTitle,
                color = if (selected) litText else if (tuned) NuvioTheme.colors.Info else NuvioTheme.colors.TextSecondary,
                modifier = Modifier.width(44.dp))
            Text(ch.name, style = NuvioTheme.textStyles.cardTitle, color = if (selected) litText else NuvioTheme.colors.TextPrimary,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.width(lineW).fillMaxHeight()) {
            val ws = s.guideStart
            val we = ws + RetroBoxSession.WINDOW_SECONDS
            ch.programs.filter { it.stop > ws && it.start < we }.forEach { p ->
                val a = maxOf(p.start, ws)
                val b = minOf(p.stop, we)
                val isSel = selected && p.start <= s.guideCursor && s.guideCursor < p.stop
                val airing = p.start <= now && now < p.stop
                val fill: Color = when {
                    isSel -> lit
                    airing -> NuvioTheme.colors.SurfaceVariant
                    else -> NuvioTheme.colors.Surface
                }
                Box(
                    Modifier.offset(x = perSec * (a - ws).toFloat()).width(perSec * (b - a).toFloat()).fillMaxHeight()
                        .padding(end = NuvioTheme.spacing.xxs).skinCard(shape, fill)
                        .padding(horizontal = NuvioTheme.spacing.md),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        Text(p.title, style = NuvioTheme.textStyles.bodyCompact,
                            color = if (isSel) litText else NuvioTheme.colors.TextPrimary, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        val sub = if (p.status == "bad") stringResource(R.string.retrobox_off_air) else p.episodeTag
                        if (sub.isNotBlank()) Text(sub, style = NuvioTheme.textStyles.badge,
                            color = if (isSel) litText else NuvioTheme.colors.TextSecondary, maxLines = 1)
                    }
                }
            }
        }
    }
}
