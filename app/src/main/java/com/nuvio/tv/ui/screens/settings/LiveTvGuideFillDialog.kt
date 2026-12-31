package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.livetv.data.GuideHelpers
import com.nuvio.tv.livetv.ui.LiveTvSettingsViewModel
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay
import java.util.Locale

/** Fill Missing Guide: a switch for each country the channels are from; nothing downloads until it's saved. */
@Composable
internal fun GuideFillDialog(viewModel: LiveTvSettingsViewModel, onDismiss: () -> Unit) {
    var countries by remember { mutableStateOf<List<GuideHelpers.Country>?>(null) }
    var on by remember { mutableStateOf(emptySet<String>()) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        val found = viewModel.guideCountries()
        on = found.filter { it.on }.mapTo(HashSet()) { it.code }
        countries = found
        delay(80)
        runCatching { first.requestFocus() }
    }
    val rows = countries ?: return
    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.guide_fill_title),
        subtitle = stringResource(R.string.guide_fill_dialog),
        width = 560.dp
    ) {
        val jumps = com.nuvio.tv.ui.components.rememberLongListJumps() // ▶ to the buttons, ◀ to the top
        if (rows.isEmpty()) Text(
            text = stringResource(R.string.guide_fill_none),
            style = MaterialTheme.typography.bodySmall,
            color = NuvioTheme.colors.TextSecondary,
            modifier = Modifier.fillMaxWidth()
        ) else LazyColumn(
            state = jumps.state,
            modifier = Modifier.heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xxs)
        ) {
            itemsIndexed(rows, key = { _, c -> c.code }) { i, c ->
                SettingsToggleRow(
                    title = if (c.code == "lat") stringResource(R.string.guide_fill_latin) else countryName(c.code),
                    subtitle = stringResource(R.string.guide_fill_missing, c.missing, c.channels),
                    checked = c.code in on,
                    onToggle = { on = if (c.code in on) on - c.code else on + c.code },
                    modifier = (if (i == 0) Modifier.focusRequester(first) else Modifier).then(jumps.item(first = i == 0))
                )
            }
        }
        SettingsDialogActionRow {
            SettingsDialogActionButton(
                text = stringResource(if (rows.isEmpty()) R.string.iptv_settings_done else R.string.guide_fill_save),
                onClick = { if (rows.isNotEmpty()) viewModel.setGuideCountries(on); onDismiss() },
                primary = true,
                modifier = jumps.actions().then(jumps.leftmostAction()).then(if (rows.isEmpty()) Modifier.focusRequester(first) else Modifier)
            )
        }
    }
}

private fun countryName(code: String): String =
    Locale("", if (code == "uk") "GB" else code.uppercase(Locale.ROOT)).getDisplayCountry(Locale.getDefault())
