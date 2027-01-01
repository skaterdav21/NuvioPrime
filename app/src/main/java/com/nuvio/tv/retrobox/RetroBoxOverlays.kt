package com.nuvio.tv.retrobox

import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.skinCard
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay

/** A clock that ticks every second, for banners, countdowns and progress. */
@Composable
internal fun rememberRetroNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/** A clock time in the TV's own 12 or 24 hour style. */
internal fun retroTime(context: Context, epochSec: Double): String =
    android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date((epochSec * 1000).toLong()))

internal fun retroDuration(context: Context, sec: Int): String =
    if (sec >= 3600) context.getString(R.string.retrobox_hours_minutes, sec / 3600, (sec % 3600) / 60)
    else context.getString(R.string.retrobox_minutes, (sec + 59) / 60)

internal fun RbProgram.metaLine(context: Context): String =
    listOf(episodeTag, year, rating, "${retroTime(context, start)} – ${retroTime(context, stop)}")
        .filter { it.isNotBlank() }.joinToString("  ·  ")

internal fun statusText(context: Context, s: RbStatus): String =
    context.getString(s.text).let { if (s.detail.isNotBlank()) "$it (${s.detail})" else it }

/** The bottom banner: channel number and name, what's on with its progress, and what's next. */
@Composable
internal fun RetroBanner(modifier: Modifier = Modifier) {
    val s = RetroBoxSession
    val ch = s.current ?: return
    val context = LocalContext.current
    val t = s.tune
    val p = t?.program?.takeIf { t.mode != "offair" }
    val shape = RoundedCornerShape(NuvioTheme.radii.lg)
    Row(
        modifier.fillMaxWidth().padding(NuvioTheme.spacing.xl).skinCard(shape, NuvioTheme.colors.BackgroundElevated).padding(NuvioTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ch.num.toString(), style = NuvioTheme.textStyles.display, color = NuvioTheme.colors.TextPrimary)
            Text(ch.name, style = NuvioTheme.textStyles.metadata, color = NuvioTheme.colors.TextSecondary,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(NuvioTheme.spacing.lg))
        p?.poster?.let {
            AsyncImage(it, null, Modifier.height(110.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(NuvioTheme.radii.sm)),
                contentScale = ContentScale.Crop)
            Spacer(Modifier.width(NuvioTheme.spacing.lg))
        }
        Column(Modifier.weight(1f)) {
            if (p != null) {
                Text(p.title, style = NuvioTheme.textStyles.headline, color = NuvioTheme.colors.TextPrimary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(p.metaLine(context), style = NuvioTheme.textStyles.metadata, color = NuvioTheme.colors.TextSecondary)
                Spacer(Modifier.height(NuvioTheme.spacing.sm))
                val now = System.currentTimeMillis() / 1000.0
                val frac = ((now - p.start) / (p.stop - p.start)).toFloat().coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(NuvioTheme.spacing.xs).skinCard(shape, NuvioTheme.colors.Border)) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(NuvioTheme.colors.TextPrimary))
                }
                Spacer(Modifier.height(NuvioTheme.spacing.sm))
                Text(p.overview, style = NuvioTheme.textStyles.bodyCompact, color = NuvioTheme.colors.TextSecondary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else {
                Text(s.status?.let { statusText(context, it) } ?: stringResource(R.string.retrobox_status_tuning),
                    style = NuvioTheme.textStyles.headline, color = NuvioTheme.colors.TextPrimary)
            }
            t?.next?.let {
                Text(stringResource(R.string.retrobox_next_at, retroTime(context, it.start), it.label),
                    style = NuvioTheme.textStyles.metadata, color = NuvioTheme.colors.TextTertiary, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = NuvioTheme.spacing.xs))
            }
        }
        Spacer(Modifier.width(NuvioTheme.spacing.lg))
        Column(horizontalAlignment = Alignment.End) {
            Text(retroTime(context, System.currentTimeMillis() / 1000.0), style = NuvioTheme.textStyles.sectionTitle,
                color = NuvioTheme.colors.TextPrimary)
            Text(stringResource(R.string.retrobox_hint_player), style = NuvioTheme.textStyles.badge,
                color = NuvioTheme.colors.TextTertiary)
        }
    }
}

/** Between the end of a show and the top of its slot: what's next and when. */
@Composable
internal fun RetroIntermission(t: RbTune, compact: Boolean = false) {
    val context = LocalContext.current
    val next = t.next ?: t.program
    Box(Modifier.fillMaxSize().background(NuvioTheme.colors.Background)) {
        next?.backdrop?.let {
            AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(RetroBoxLook.Scrim))
        }
        Row(Modifier.align(Alignment.Center).padding(NuvioTheme.spacing.xxl), verticalAlignment = Alignment.CenterVertically) {
            if (!compact) next?.poster?.let {
                AsyncImage(it, null, Modifier.height(300.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(NuvioTheme.radii.md)),
                    contentScale = ContentScale.Crop)
                Spacer(Modifier.width(NuvioTheme.spacing.xxl))
            }
            Column(Modifier.width(if (compact) 360.dp else 560.dp)) {
                RetroBoxSession.current?.let {
                    Text("${it.num}  ${it.name}", style = NuvioTheme.textStyles.metadata, color = NuvioTheme.colors.TextSecondary)
                }
                Text(stringResource(R.string.retrobox_up_next), style = NuvioTheme.textStyles.display,
                    color = NuvioTheme.colors.TextPrimary)
                t.next?.let { n ->
                    Text(n.title, style = NuvioTheme.textStyles.headline, color = NuvioTheme.colors.TextPrimary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOf(n.episodeTag, n.year, n.rating).filter { it.isNotBlank() }.joinToString("  ·  "),
                        style = NuvioTheme.textStyles.metadata, color = NuvioTheme.colors.TextSecondary)
                    if (!compact) Text(n.overview, style = NuvioTheme.textStyles.body, color = NuvioTheme.colors.TextSecondary,
                        maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = NuvioTheme.spacing.sm))
                }
                Spacer(Modifier.height(NuvioTheme.spacing.lg))
                Text(stringResource(R.string.retrobox_starts_at, retroTime(context, t.resumeAt),
                    retroDuration(context, RetroBoxSession.secondsUntil(t.resumeAt))),
                    style = NuvioTheme.textStyles.sectionTitle, color = NuvioTheme.colors.TextPrimary)
            }
        }
    }
}

/** Colour bars and "Please Stand By", for errors and programs that won't play. */
@Composable
internal fun RetroStandBy(status: RbStatus?, compact: Boolean = false) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().weight(1f)) {
            RetroBoxLook.StandByBars.forEach { Box(Modifier.weight(1f).fillMaxHeight().background(it)) }
        }
        Column(
            Modifier.fillMaxWidth().background(NuvioTheme.colors.Background).padding(NuvioTheme.spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            RetroBoxSession.current?.let {
                Text("${it.num}  ${it.name}", style = NuvioTheme.textStyles.metadata, color = NuvioTheme.colors.TextSecondary)
            }
            Text(stringResource(R.string.retrobox_stand_by),
                style = if (compact) NuvioTheme.textStyles.sectionTitle else NuvioTheme.textStyles.display,
                color = NuvioTheme.colors.TextPrimary)
            status?.let {
                Text(statusText(context, it), style = NuvioTheme.textStyles.metadata, color = NuvioTheme.colors.TextSecondary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Whatever belongs over the video right now: Up Next, stand-by, or a tuning note. */
@Composable
internal fun RetroVideoOverlay(compact: Boolean) {
    val s = RetroBoxSession
    val t = s.tune
    val st = s.status
    when {
        t?.mode == "intermission" -> RetroIntermission(t, compact)
        st != null && st.standBy -> RetroStandBy(st, compact)
        st != null || s.buffering -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(st?.let { statusText(LocalContext.current, it) } ?: stringResource(R.string.retrobox_status_tuning),
                style = NuvioTheme.textStyles.sectionTitle, color = NuvioTheme.colors.TextPrimary)
        }
    }
}
