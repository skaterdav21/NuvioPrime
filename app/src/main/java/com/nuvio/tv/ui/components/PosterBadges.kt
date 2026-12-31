package com.nuvio.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.zIndex
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.prime.PrimeHome
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.accentBrush
import java.util.Locale

/** What a poster says in its top left corner: a new episode of a show you follow, and its IMDb rating (Settings > Layout). */
@Composable
internal fun BoxScope.PosterBadges(item: MetaPreview?) {
    if (item == null) return
    val new = PrimeHome.newEpisodes && PrimeHome.fresh.let { fresh -> item.id in fresh || item.imdbId?.let { it in fresh } == true }
    val rating = item.imdbRating?.takeIf { PrimeHome.ratings && it > 0f }
    if (!new && rating == null) return
    Column(
        modifier = Modifier.align(Alignment.TopStart).padding(NuvioTheme.spacing.sm).zIndex(2f),
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs)
    ) {
        if (new) PosterBadge(stringResource(R.string.cw_new_episode_short), NuvioTheme.palette.accentBrush(), NuvioTheme.palette.onSecondary)
        if (rating != null) PosterBadge(
            stringResource(R.string.prime_poster_rating, String.format(Locale.US, "%.1f", rating)),
            SolidColor(NuvioTheme.colors.Background.copy(alpha = 0.8f)),
            NuvioTheme.colors.TextPrimary
        )
    }
}

@Composable
private fun PosterBadge(text: String, fill: Brush, words: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = words,
        maxLines = 1,
        modifier = Modifier
            .background(fill, RoundedCornerShape(NuvioTheme.skin.parts.badgeCorner))
            .padding(horizontal = NuvioTheme.spacing.xs, vertical = NuvioTheme.spacing.xxs)
    )
}
