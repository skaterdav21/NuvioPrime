package com.nuvio.tv.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.util.formatRuntimeMinutes
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.listSeason
import com.nuvio.tv.ui.components.NuvioRowCard
import com.nuvio.tv.ui.components.pageRowFade
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.formatHeroRuntime
import com.nuvio.tv.ui.util.spokenHeading
import java.util.Locale

/**
 * The parts of a title's page that only its "All Sections on One Page" layout has (Settings → Layout → Detail Page),
 * after Nuvio Legacy's: how far along a show is, and the facts at the foot. The other rows are the page's own sections.
 */

/** How much of one season has been watched, counting only episodes that are out. */
internal data class SeasonProgress(val season: Int, val watched: Int, val total: Int)

/** How much of a show has been watched. [minutesLeft]: null when its episodes' lengths aren't known. */
internal data class ShowProgress(val seasons: List<SeasonProgress>, val minutesLeft: Int?) {
    val watched = seasons.sumOf { it.watched }
    val total = seasons.sumOf { it.total }
}

/** [aired]: the episodes out so far, without specials. [usualMinutes] stands in for an episode without a length of its own. */
internal fun showProgress(aired: List<Video>, usualMinutes: Int?, isWatched: (Video) -> Boolean): ShowProgress? {
    val seasons = aired.distinctBy { it.season to it.episode }.groupBy { it.listSeason ?: return null }
        .map { (season, episodes) -> SeasonProgress(season, episodes.count(isWatched), episodes.size) }
        .filter { it.season > 0 }.sortedBy { it.season }
    if (seasons.isEmpty()) return null
    val left = aired.distinctBy { it.season to it.episode }.filterNot(isWatched)
    val minutes = left.map { it.runtime?.takeIf { m -> m > 0 } ?: usualMinutes }
    return ShowProgress(seasons, if (minutes.any { it == null }) null else minutes.sumOf { it ?: 0 })
}

/** A title over a row of the page, as Cast's. */
@Composable
internal fun DetailRowTitle(text: String, modifier: Modifier = Modifier) = Text(
    text = text,
    style = MaterialTheme.typography.titleLarge,
    color = NuvioTheme.colors.TextPrimary,
    modifier = modifier.spokenHeading().padding(start = detailPageSide(), end = detailPageSide(), top = 20.dp, bottom = NuvioTheme.spacing.xs)
)

@Composable
private fun detailPageSide(): Dp = com.nuvio.tv.mobile.mobileDp(NuvioTheme.spacing.xxxl, 16.dp)

/** Your Progress: the whole show in a line, then each season with its bar. OK on a season shows its episodes. */
@Composable
internal fun ShowProgressSection(progress: ShowProgress, selectedSeason: Int, onSeason: (Int) -> Unit) {
    val state = rememberLazyListState()
    Column(Modifier.fillMaxWidth().padding(bottom = NuvioTheme.spacing.sm)) {
        DetailRowTitle(stringResource(R.string.detail_progress_title))
        val left = progress.total - progress.watched
        val time = progress.minutesLeft?.takeIf { left > 0 }?.let { formatRuntimeMinutes(it) }
        Text(
            text = listOfNotNull(
                pluralStringResource(R.plurals.detail_progress_watched, progress.total, progress.watched, progress.total),
                stringResource(R.string.detail_progress_percent, progress.watched * 100 / progress.total),
                when {
                    left == 0 -> stringResource(R.string.detail_progress_done)
                    time != null -> stringResource(R.string.detail_progress_left, time)
                    else -> null
                }
            ).joinToString("  •  "),
            style = MaterialTheme.typography.bodyMedium,
            color = NuvioTheme.colors.TextSecondary,
            modifier = Modifier.padding(horizontal = detailPageSide())
        )
        WatchedBar(
            progress.watched, progress.total,
            Modifier.padding(horizontal = detailPageSide(), vertical = NuvioTheme.spacing.sm).fillMaxWidth(0.5f)
        )
        LazyRow(
            state = state,
            modifier = Modifier.pageRowFade(state).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = detailPageSide(), vertical = NuvioTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            items(progress.seasons, key = { it.season }) { season ->
                NuvioRowCard(onClick = { onSeason(season.season) }, modifier = Modifier.width(168.dp)) {
                    Column(Modifier.fillMaxWidth().padding(NuvioTheme.spacing.md), verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs)) {
                        Text(
                            text = stringResource(R.string.episodes_season, season.season),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (season.season == selectedSeason) NuvioTheme.colors.TextPrimary else NuvioTheme.colors.TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.detail_progress_season, season.watched, season.total),
                            style = MaterialTheme.typography.bodySmall,
                            color = NuvioTheme.colors.TextSecondary,
                            maxLines = 1
                        )
                        WatchedBar(season.watched, season.total, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchedBar(watched: Int, total: Int, modifier: Modifier) {
    Box(modifier.height(5.dp).clip(CircleShape).background(NuvioTheme.colors.TextPrimary.copy(alpha = 0.16f))) {
        if (watched > 0) Box(
            Modifier.fillMaxWidth((watched.toFloat() / total).coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape)
                .background(NuvioTheme.colors.Secondary)
        )
    }
}

/** What the facts at the foot of the page say, in order; only what is known. */
@Composable
internal fun detailFacts(meta: Meta, isShow: Boolean): List<Pair<String, String>> {
    val aired = remember(meta.videos) { meta.videos.filter { (it.season ?: 0) > 0 } }
    fun day(raw: String?) = raw?.take(10)?.takeIf { it.length == 10 }?.let { formatReleaseDate(it) }?.takeIf { it.isNotBlank() }
    val language = remember(meta.language) {
        meta.language?.split(',')?.joinToString { code -> code.trim().let { if (it.length == 2) Locale(it).getDisplayLanguage(Locale.getDefault()) else it } }
    }
    return listOf(
        R.string.detail_fact_status to meta.status,
        (if (isShow) R.string.detail_fact_first_aired else R.string.detail_fact_released) to (day(meta.released) ?: meta.releaseInfo),
        R.string.detail_fact_runtime to formatHeroRuntime(meta.runtime),
        R.string.detail_fact_seasons to aired.mapNotNull { it.season }.distinct().size.takeIf { isShow && it > 0 }?.toString(),
        R.string.detail_fact_episodes to aired.size.takeIf { isShow && it > 0 }?.toString(),
        R.string.detail_fact_age_rating to meta.ageRating,
        R.string.detail_fact_imdb to meta.imdbRating?.takeIf { it > 0f }?.let { String.format(Locale.getDefault(), "%.1f", it) },
        R.string.detail_fact_genres to meta.genres.joinToString(),
        R.string.detail_fact_director to meta.director.joinToString(),
        R.string.detail_fact_writers to meta.writer.take(4).joinToString(),
        R.string.detail_fact_country to meta.country,
        R.string.detail_fact_language to language,
        R.string.detail_fact_awards to meta.awards
    ).mapNotNull { (label, value) -> value?.trim()?.takeIf { it.isNotEmpty() && it != "N/A" }?.let { stringResource(label) to it } }
}

/** Details: the facts in two columns on one card, so the remote can reach the foot of the page. OK opens the whole description. */
@Composable
internal fun DetailFactsSection(facts: List<Pair<String, String>>, onOpen: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = NuvioTheme.spacing.xl)) {
        DetailRowTitle(stringResource(R.string.detail_facts_title), Modifier.padding(bottom = NuvioTheme.spacing.sm))
        NuvioRowCard(onClick = onOpen, modifier = Modifier.padding(horizontal = detailPageSide()).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(NuvioTheme.spacing.lg), horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xl)) {
                val half = (facts.size + 1) / 2
                listOf(facts.take(half), facts.drop(half)).forEach { column ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)) {
                        column.forEach { (label, value) ->
                            Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)) {
                                Text(label, Modifier.width(104.dp), style = MaterialTheme.typography.bodyMedium, color = NuvioTheme.colors.TextTertiary)
                                Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = NuvioTheme.colors.TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
