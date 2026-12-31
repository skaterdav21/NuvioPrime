package com.nuvio.tv.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.R
import com.nuvio.tv.core.prime.PrimeHome
import com.nuvio.tv.core.subtitles.SubtitleTranslation

/** Home's clean-up and poster badges, in Settings > Layout. */
@Composable
internal fun PrimeHomeSettingsItems() {
    val hideDuplicates by PrimeHome.hideDuplicates.collectAsStateWithLifecycle()
    SettingsToggleRow(
        title = stringResource(R.string.prime_hide_duplicates),
        subtitle = stringResource(R.string.prime_hide_duplicates_sub),
        checked = hideDuplicates,
        onToggle = { PrimeHome.setHideDuplicates(!hideDuplicates) }
    )
    SettingsToggleRow(
        title = stringResource(R.string.prime_ratings),
        subtitle = stringResource(R.string.prime_ratings_sub),
        checked = PrimeHome.ratings,
        onToggle = { PrimeHome.showRatings(!PrimeHome.ratings) }
    )
    SettingsToggleRow(
        title = stringResource(R.string.prime_new_episodes),
        subtitle = stringResource(R.string.prime_new_episodes_sub),
        checked = PrimeHome.newEpisodes,
        onToggle = { PrimeHome.showNewEpisodes(!PrimeHome.newEpisodes) }
    )
}

/** AI subtitle translation, in Settings > Playback > Subtitles. */
@Composable
internal fun SubtitleTranslationSettingsItem(enabled: Boolean, hasLanguage: Boolean) {
    val context = LocalContext.current
    val translation = remember(context) { SubtitleTranslation.of(context) }
    val on by translation.enabled.collectAsStateWithLifecycle()
    val hasKey by translation.hasKey.collectAsStateWithLifecycle()
    SettingsToggleRow(
        title = stringResource(R.string.prime_translate_subtitles),
        subtitle = stringResource(
            when {
                !hasKey -> R.string.prime_translate_subtitles_needs_key
                !hasLanguage -> R.string.prime_translate_subtitles_needs_language
                else -> R.string.prime_translate_subtitles_sub
            }
        ),
        checked = on,
        onToggle = { translation.setEnabled(!on) },
        enabled = enabled
    )
}
