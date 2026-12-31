package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.domain.model.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShowProgressTest {
    private fun episode(season: Int, number: Int, minutes: Int? = null) =
        Video("s$season e$number", "Episode", null, null, season = season, episode = number, overview = null, runtime = minutes)

    @Test fun `each season counts what has been watched, and the time left adds up`() {
        val aired = listOf(episode(1, 1, 40), episode(1, 2, 50), episode(2, 1), episode(2, 2, 60))
        val progress = showProgress(aired, usualMinutes = 45) { it.season == 1 && it.episode == 1 }!!
        assertEquals(listOf(SeasonProgress(1, 1, 2), SeasonProgress(2, 0, 2)), progress.seasons)
        assertEquals(1 to 4, progress.watched to progress.total)
        assertEquals(50 + 45 + 60, progress.minutesLeft)
    }

    @Test fun `no guess at the time left when a length isn't known`() =
        assertNull(showProgress(listOf(episode(1, 1), episode(1, 2, 30)), usualMinutes = null) { false }!!.minutesLeft)

    @Test fun `specials and a show with nothing out yet have no progress`() {
        assertNull(showProgress(emptyList(), 30) { false })
        assertNull(showProgress(listOf(episode(0, 1)), 30) { true })
    }
}
