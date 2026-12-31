package com.nuvio.tv.ui.screens.home

import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.prime.PrimeHome
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.MetaPreview
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val FRESH_MS = 3L * 24 * 60 * 60 * 1000

/** A title's ids: one add-on lists a film by its IMDb id, another by its own with the IMDb id beside it. */
private fun MetaPreview.ids(): List<String> =
    listOfNotNull(id.takeIf { it.isNotBlank() }, imdbId?.trim()?.takeIf { it.startsWith("tt") })

/** [rows] with each title only in the first row that has it, from the top. Loading placeholders stay. */
internal fun withoutDuplicateTitles(rows: List<CatalogRow>): List<CatalogRow> {
    val seen = HashSet<String>()
    return rows.map { row ->
        val here = HashSet<String>()
        val kept = row.items.filter { item ->
            if (item.id.startsWith("__placeholder_")) return@filter true
            val ids = item.ids()
            here += ids
            ids.none { it in seen }
        }
        seen += here
        if (kept.size == row.items.size) row else row.copy(items = kept)
    }
}

/** The shows in [items] whose next episode came out in the last three days. */
internal fun freshShows(items: List<ContinueWatchingItem>, now: Long = System.currentTimeMillis()): Set<String> =
    items.filterIsInstance<ContinueWatchingItem.NextUp>()
        .filter { it.info.isReleaseAlert && now - (it.info.releaseTimestamp ?: 0L) in 0..FRESH_MS }
        .map { it.info.contentId }
        .filterTo(HashSet()) { it.isNotBlank() }

/** Keeps Home in step with [PrimeHome]. */
internal fun HomeViewModel.observePrimeHome() {
    viewModelScope.launch {
        PrimeHome.hideDuplicates.drop(1).collect { scheduleUpdateCatalogRows() }
    }
    viewModelScope.launch {
        _uiState.map { it.continueWatchingItems }.distinctUntilChanged().collect { PrimeHome.fresh = freshShows(it) }
    }
}
