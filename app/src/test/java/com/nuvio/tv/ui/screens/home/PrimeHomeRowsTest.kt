package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PrimeHomeRowsTest {
    private fun title(id: String, imdb: String? = null) = MetaPreview(
        id = id, type = ContentType.MOVIE, name = id, poster = null, posterShape = PosterShape.POSTER, background = null,
        logo = null, description = null, releaseInfo = null, imdbRating = null, genres = emptyList(), imdbId = imdb
    )

    private fun row(name: String, vararg items: MetaPreview) = CatalogRow(
        addonId = "a", addonName = "a", addonBaseUrl = "a", catalogId = name, catalogName = name, type = ContentType.MOVIE, items = items.toList()
    )

    @Test
    fun `a title stays only in the first row that has it, whichever id it goes by`() {
        val first = row("one", title("tt1"), title("tmdb:2", "tt2"))
        val rows = withoutDuplicateTitles(listOf(first, row("two", title("tt2"), title("tt3")), row("three", title("tt1"))))
        assertSame(first, rows[0])
        assertEquals(listOf("tt3"), rows[1].items.map { it.id })
        assertEquals(emptyList<MetaPreview>(), rows[2].items)
    }

    @Test
    fun `loading placeholders are never duplicates`() {
        val loading = row("one", title("__placeholder_x_0"))
        assertEquals(1, withoutDuplicateTitles(listOf(loading, loading))[1].items.size)
    }
}
