package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.nuvio.tv.data.local.PauseScreenPart
import com.nuvio.tv.domain.model.MetaCastMember
import com.nuvio.tv.domain.model.PersonDetail
import com.nuvio.tv.ui.components.MDBListRatingsRow
import android.text.format.DateFormat
import java.util.Date
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.util.localizeEpisodeTitle

private val PAUSE_DIM = Color.Black.copy(alpha = 0.5f)

/** Below these heights (phones, large text) parts are left out so nothing is cut off. */
private val HEIGHT_FOR_REVIEWS = 460.dp
private val HEIGHT_FOR_DESCRIPTION = 385.dp
private val HEIGHT_FOR_CAST = 290.dp

@Composable
internal fun PauseOverlay(
    visible: Boolean,
    onClose: () -> Unit,
    title: String,
    logo: String?,
    episodeTitle: String?,
    season: Int?,
    episode: Int?,
    year: String?,
    type: String?,
    description: String?,
    cast: List<MetaCastMember>,
    extras: PauseScreenExtras,
    timeline: StateFlow<PlaybackTimelineState>,
    modifier: Modifier = Modifier,
    showClock: Boolean = true,
    xRay: PauseXRay = remember { PauseXRay() },
    chapters: List<PlayerChapter> = emptyList(),
    onSeekTo: (Long) -> Unit = {},
    loadPerson: suspend (Int) -> PersonDetail? = { null }
) {
    val castShown = PauseScreenPart.CAST in extras.parts
    // This episode's own people once TMDB has answered, the title's until then.
    val people = remember(extras.people, cast, castShown) {
        if (castShown) extras.people.ifEmpty { pauseCastOrder(mergePauseCast(cast)) } else emptyList()
    }
    val hasXRay = xRayTabs(people, chapters, extras, description).isNotEmpty()
    SideEffect { xRay.available = hasXRay }

    PlayerOverlayScaffold(
        visible = visible,
        onDismiss = onClose,
        modifier = modifier,
        captureKeys = false,
        dismissOnBackgroundClick = true,
        overlayTint = PAUSE_DIM,
        dimmed = PauseScreenPart.DIM in extras.parts,
        bottomBandAlpha = 0.6f, // The details are white text over whatever picture is paused
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = NuvioTheme.spacing.huge,
            end = NuvioTheme.spacing.huge,
            top = 28.dp,
            bottom = 36.dp
        ),
        topEndContent = {
            Column(horizontalAlignment = Alignment.End) {
                if (showClock) PauseOverlayClock()
                if (hasXRay && !xRay.open) {
                    Text(
                        text = stringResource(R.string.xray_hint),
                        style = MaterialTheme.typography.titleSmall,
                        color = NuvioTheme.colors.TextSecondary
                    )
                }
            }
        }
    ) {
        if (xRay.open) {
            val position by timeline.collectAsState()
            PauseXRayPanel(xRay, people, chapters, position.currentPosition, extras, description, onSeekTo, loadPerson)
        } else {
            PauseMetadataView(
                title = title,
                logo = logo,
                episodeTitle = episodeTitle,
                season = season,
                episode = episode,
                year = year,
                type = type,
                description = description,
                cast = people,
                extras = extras,
                timeline = timeline,
                onCastSelected = { xRay.show(it) }
            )
        }
    }
}

@Composable
private fun PauseOverlayClock(modifier: Modifier = Modifier) {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    val formatter = remember(context) { DateFormat.getTimeFormat(context) }

    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMillis = current
            val delayMs = (60_000L - (current % 60_000L)).coerceAtLeast(1_000L)
            delay(delayMs)
        }
    }

    Text(
        text = formatter.format(Date(nowMillis)),
        style = MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 34.sp
        ),
        color = Color.White.copy(alpha = 0.95f),
        modifier = modifier
    )
}

@Composable
private fun PauseMetadataView(
    title: String,
    logo: String?,
    episodeTitle: String?,
    season: Int?,
    episode: Int?,
    year: String?,
    type: String?,
    description: String?,
    cast: List<MetaCastMember>,
    extras: PauseScreenExtras,
    timeline: StateFlow<PlaybackTimelineState>,
    onCastSelected: (MetaCastMember) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val height = maxHeight / LocalDensity.current.fontScale.coerceAtLeast(1f)
        val showReviews = height >= HEIGHT_FOR_REVIEWS && extras.reviews.isNotEmpty()
        val roomForDescription = height >= HEIGHT_FOR_DESCRIPTION

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Bottom
        ) {
            Text(
                text = stringResource(R.string.pause_you_are_watching),
                style = MaterialTheme.typography.titleSmall,
                color = NuvioTheme.colors.TextTertiary
            )

            Spacer(modifier = Modifier.height(6.dp))

            PauseTitle(title = title, logo = logo, height = if (roomForDescription) 64.dp else 40.dp)

            val isEpisode = type in listOf("series", "tv") && season != null && episode != null
            val episodeCode = if (isEpisode) stringResource(R.string.season_episode_format, season ?: 0, episode ?: 0) else null
            val episodeName = episodeTitle?.takeIf { it.isNotBlank() }?.localizeEpisodeTitle(LocalContext.current)
            val episodeLine = listOfNotNull(episodeCode, episodeName).joinToString(" • ")
            if (episodeLine.isNotEmpty()) {
                Text(
                    text = episodeLine,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            val details = (listOfNotNull(year?.takeIf { it.isNotBlank() }) + extras.details).joinToString(" • ")
            if (details.isNotEmpty()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NuvioTheme.colors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = NuvioTheme.spacing.xs)
                )
            }

            LateRow(visible = extras.ratings != null) {
                extras.ratings?.let { ratings ->
                    MDBListRatingsRow(
                        ratings = ratings,
                        order = extras.ratingOrder,
                        iconSize = 20.dp,
                        modifier = Modifier.padding(top = NuvioTheme.spacing.sm)
                    )
                }
            }

            if (roomForDescription && !description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDirection = description.contentTextDirection()
                    ),
                    color = NuvioTheme.colors.TextSecondary,
                    maxLines = if (showReviews) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .padding(top = NuvioTheme.spacing.sm)
                )
            }

            LateRow(visible = showReviews) {
                PauseReviewCard(
                    reviews = extras.reviews,
                    modifier = Modifier.padding(top = NuvioTheme.spacing.md)
                )
            }

            if (cast.isNotEmpty() && height >= HEIGHT_FOR_CAST) {
                PauseCastRow(
                    cast = cast,
                    onCastSelected = onCastSelected,
                    modifier = Modifier.padding(top = 14.dp)
                )
            }

            PauseProgress(timeline = timeline, modifier = Modifier.padding(top = NuvioTheme.spacing.lg))
        }
    }
}

/** Ratings and reviews can arrive after the screen is up: they ease in instead of making it jump. */
@Composable
private fun LateRow(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(300)) + expandVertically(tween(300)),
        exit = ExitTransition.None
    ) {
        content()
    }
}

@Composable
private fun PauseTitle(title: String, logo: String?, height: Dp) {
    var logoFailed by remember(logo) { mutableStateOf(false) }
    if (!logo.isNullOrBlank() && !logoFailed) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(logo)
                .memoryCacheKey(logo)
                .crossfade(true)
                .build(),
            contentDescription = title,
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomStart,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .height(height),
            onError = { logoFailed = true }
        )
    } else {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge.copy(textDirection = title.contentTextDirection()),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Directors, writers and actors arrive as one list, so a person credited more than once (for example
 * a director who also acts) would get one chip per credit. Keep one entry per person, in first-seen
 * order, with their roles joined.
 */
internal fun mergePauseCast(cast: List<MetaCastMember>): List<MetaCastMember> {
    val merged = LinkedHashMap<String, MetaCastMember>()
    for (member in cast) {
        val key = member.tmdbId?.let { "tmdb:$it" } ?: "name:${member.name.trim().lowercase()}"
        val existing = merged[key]
        if (existing == null) {
            merged[key] = member
            continue
        }
        val roles = listOfNotNull(existing.character, member.character)
            .flatMap { it.split(" / ") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        merged[key] = existing.copy(
            character = roles.joinToString(" / ").ifEmpty { null },
            photo = existing.photo ?: member.photo
        )
    }
    return merged.values.toList()
}
