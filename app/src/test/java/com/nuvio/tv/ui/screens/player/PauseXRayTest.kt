package com.nuvio.tv.ui.screens.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.nuvio.tv.R
import com.nuvio.tv.core.tmdb.xRayPeople
import com.nuvio.tv.data.remote.api.TmdbCastMember
import com.nuvio.tv.data.remote.api.TmdbCreditsResponse
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaCastMember
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PersonDetail
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.TraktCommentReview
import com.nuvio.tv.ui.testing.assertNothingCutOff
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi", application = android.app.Application::class)
class PauseXRayTest {
    @get:Rule val compose = createComposeRule()

    private val people = List(12) { MetaCastMember(name = "A Rather Long Actor Name $it", character = "Someone $it") }
    private val chapters = List(9) { PlayerChapter(startMs = it * 60_000L, title = "A chapter with quite a long name of its own $it") }
    private val extras = PauseScreenExtras(
        people = people,
        reviews = List(4) { TraktCommentReview(id = it.toLong(), authorDisplayName = "Someone", comment = "Tense from first to last, $it. ".repeat(12), rating = 8) },
        facts = listOf(PauseFact(R.string.xray_fact_director, "A Director"), PauseFact(R.string.xray_fact_awards, "Many awards ".repeat(20)))
    )

    private fun settle() { compose.mainClock.advanceTimeBy(800); compose.waitForIdle() }

    private fun show(xRay: PauseXRay) {
        compose.setContent {
            NuvioTheme {
                PauseOverlay(
                    visible = true, onClose = {}, title = "A Show", logo = null, episodeTitle = "The Episode", season = 1, episode = 2,
                    year = "2020", type = "series", description = "What happens in it. ".repeat(40), cast = emptyList(), extras = extras,
                    timeline = MutableStateFlow(PlaybackTimelineState(currentPosition = 200_000L, duration = 600_000L)),
                    xRay = xRay, chapters = chapters
                )
            }
        }
        settle()
    }

    private fun whole(page: XRayTab) {
        show(PauseXRay().apply { show(); tab = page })
        compose.assertNothingCutOff { settle() }
    }

    @Test fun `the cast page is whole`() = whole(XRayTab.CAST)
    @Test fun `the scenes page is whole`() = whole(XRayTab.SCENES)
    @Test fun `the reviews page is whole`() = whole(XRayTab.REVIEWS)
    @Test fun `the about page is whole`() = whole(XRayTab.ABOUT)

    @Test
    fun `X-Ray opens on the first actor, and comes back to the one whose page was open`() {
        val xRay = PauseXRay().apply { show() }
        show(xRay)
        compose.onNode(isFocused() and hasText("A Rather Long Actor Name 0", substring = true)).assertIsFocused()
        xRay.lastPerson = people[2]
        xRay.person = people[2]
        settle()
        compose.onNodeWithText("Back to X-Ray").assertIsFocused()
        assertTrue(xRay.back())
        settle()
        compose.onNode(isFocused() and hasText("A Rather Long Actor Name 2", substring = true)).assertIsFocused()
    }

    @Test
    fun `Up from any card goes to the open page's own tab`() {
        show(PauseXRay().apply { show() })
        fun press(key: Key) { compose.onRoot().performKeyInput { pressKey(key) }; settle() }
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.DirectionUp)
        compose.onNodeWithText("Cast").assertIsFocused()
    }

    @Test
    fun `Back leaves the actor, then X-Ray, then is the player's own`() {
        val xRay = PauseXRay().apply { show(people[0]) }
        assertTrue(xRay.back())
        assertTrue(xRay.open)
        assertTrue(xRay.back())
        assertFalse(xRay.open)
        assertFalse(xRay.back())
    }

    @Test
    fun `an episode's guests come after its regulars, and nobody twice`() {
        val credits = TmdbCreditsResponse(
            cast = listOf(TmdbCastMember(id = 1, name = "Regular", character = "Hero")),
            guestStars = listOf(TmdbCastMember(id = 2, name = "Guest", character = ""), TmdbCastMember(id = 1, name = "Regular"), TmdbCastMember(id = 3))
        )
        val shown = xRayPeople(credits) { null }
        assertEquals(listOf("Regular", "Guest"), shown.map { it.name })
        assertEquals(listOf("Hero", null), shown.map { it.character })
    }

    @Test
    fun `a page with nothing on it is left out`() {
        assertEquals(emptyList<XRayTab>(), xRayTabs(emptyList(), chapters.take(1), PauseScreenExtras(), " "))
        assertEquals(listOf(XRayTab.SCENES, XRayTab.ABOUT), xRayTabs(emptyList(), chapters, PauseScreenExtras(), "What happens."))
    }

    @Test
    fun `known for starts with what most people have seen`() {
        fun title(name: String, votes: Int?) = MetaPreview(
            id = name, type = ContentType.MOVIE, name = name, poster = null, posterShape = PosterShape.POSTER, background = null, logo = null,
            description = null, releaseInfo = null, imdbRating = 9f, genres = emptyList(), voteCount = votes
        )
        val person = PersonDetail(1, "A", null, null, null, null, null, null, listOf(title("Rare", 3), title("Hit", 900), title("Unrated", null)), listOf(title("Show", 50)))
        assertEquals(listOf("Hit", "Show", "Rare", "Unrated"), knownFor(person).map { it.name })
    }
}
