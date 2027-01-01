package com.nuvio.tv.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.livetv.data.UsLineup
import com.nuvio.tv.livetv.model.LiveTvSettings
import com.nuvio.tv.livetv.ui.LiveTvSettingsViewModel

/** The guide's USA Channels page: on or off, and whose local stations it shows (only cities the playlists have). */
@Composable
internal fun UsGuideSettings(s: LiveTvSettings, viewModel: LiveTvSettingsViewModel, update: ((LiveTvSettings) -> LiveTvSettings) -> Unit) {
    SettingsToggleRow(
        title = stringResource(R.string.us_guide_show),
        subtitle = stringResource(R.string.us_guide_show_desc),
        checked = s.usGuide,
        onToggle = { update { it.copy(usGuide = !it.usGuide) } }
    )
    if (!s.usGuide) return
    var cities by remember { mutableStateOf<Pair<List<String>, String?>>(emptyList<String>() to null) }
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { cities = viewModel.usCities() }
    val (found, usual) = cities
    if (found.isEmpty()) return
    val automatic = stringResource(R.string.us_guide_city_auto)
    SettingsActionRow(
        title = stringResource(R.string.us_guide_city),
        subtitle = stringResource(R.string.us_guide_city_desc),
        value = UsLineup.cityName(s.usCity.takeIf { it in found } ?: usual.orEmpty()),
        onClick = { picking = true }
    )
    if (picking) SettingsSingleChoiceDialog(
        title = stringResource(R.string.us_guide_city),
        options = listOf(SettingsPickerOption("", automatic, usual?.let(UsLineup::cityName))) + found.map { SettingsPickerOption(it, UsLineup.cityName(it)) },
        selectedValue = s.usCity.takeIf { it in found }.orEmpty(),
        onOptionSelected = { city -> update { it.copy(usCity = city) }; picking = false },
        onDismiss = { picking = false }
    )
}
