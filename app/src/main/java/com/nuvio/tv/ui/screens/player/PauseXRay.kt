package com.nuvio.tv.ui.screens.player

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaCastMember
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PersonDetail
import com.nuvio.tv.ui.components.MDBListRatingsRow
import com.nuvio.tv.ui.components.NUVIO_TAB_LIFT_ROOM
import com.nuvio.tv.ui.components.NuvioPlayerCard
import com.nuvio.tv.ui.components.NuvioTab
import com.nuvio.tv.ui.components.rowEdgeFade
import com.nuvio.tv.ui.components.skinRestFill
import com.nuvio.tv.ui.screens.cast.calculateAge
import com.nuvio.tv.ui.screens.cast.formatDateForDisplay
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.contentTextDirection

/** X-Ray over the pause screen: whether it is up, and the actor whose page is open. */
internal class PauseXRay {
    var open by mutableStateOf(false)
    var person by mutableStateOf<MetaCastMember?>(null)
    var tab by mutableStateOf<XRayTab?>(null)

    /** Whose page was open last: the highlight goes back to them. */
    var lastPerson: MetaCastMember? = null

    /** Back leaves the actor's page, then X-Ray; false when there was nothing to leave. */
    fun back(): Boolean {
        when {
            person != null -> person = null
            open -> open = false
            else -> return false
        }
        return true
    }

    /** Whether any of its pages has something on it. */
    var available = false

    /** False, and nothing happens, when X-Ray would be empty. */
    fun openIfAny(): Boolean = available.also { if (it) show() }

    fun show(member: MetaCastMember? = null) {
        person = member
        open = true
    }

    fun close() {
        person = null
        lastPerson = null
        tab = null
        open = false
    }
}

internal enum class XRayTab(@StringRes val label: Int) {
    CAST(R.string.xray_tab_cast),
    SCENES(R.string.xray_tab_scenes),
    REVIEWS(R.string.xray_tab_reviews),
    ABOUT(R.string.xray_tab_about)
}

/** The pages that have something on them. */
internal fun xRayTabs(people: List<MetaCastMember>, chapters: List<PlayerChapter>, extras: PauseScreenExtras, description: String?): List<XRayTab> =
    buildList {
        if (people.isNotEmpty()) add(XRayTab.CAST)
        if (chapters.size > 1) add(XRayTab.SCENES)
        if (extras.reviews.isNotEmpty()) add(XRayTab.REVIEWS)
        if (extras.facts.isNotEmpty() || !description.isNullOrBlank()) add(XRayTab.ABOUT)
    }

private val CARD_WIDTH = 132.dp
private val PAGE_HEIGHT = 226.dp
private val CARD_FILL = Color.Black.copy(alpha = 0.55f) // theme-check: ok: dark card over video

/** Along the bottom, so the paused picture stays in view: the pages' names, and the page that is open as a row of cards. */
@Composable
internal fun PauseXRayPanel(
    xRay: PauseXRay,
    people: List<MetaCastMember>,
    chapters: List<PlayerChapter>,
    positionMs: Long,
    extras: PauseScreenExtras,
    description: String?,
    onSeekTo: (Long) -> Unit,
    loadPerson: suspend (Int) -> PersonDetail?
) {
    val tabs = xRayTabs(people, chapters, extras, description)
    val person = xRay.person
    if (person != null) {
        XRayPerson(person, loadPerson, onBack = { xRay.person = null })
        return
    }
    val tab = xRay.tab?.takeIf { it in tabs } ?: tabs.firstOrNull() ?: return
    val tabFocus = remember { FocusRequester() }
    val pageFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!pageFocus.requestFocusAfterFrames()) tabFocus.requestFocusAfterFrames() }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
        Text(
            text = stringResource(R.string.xray_title),
            style = MaterialTheme.typography.headlineMedium,
            color = NuvioTheme.colors.TextPrimary
        )
        Row(
            modifier = Modifier.padding(top = NuvioTheme.spacing.md, bottom = NuvioTheme.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            tabs.forEach { item ->
                NuvioTab(
                    text = stringResource(item.label),
                    selected = item == tab,
                    onClick = { xRay.tab = item },
                    modifier = Modifier
                        .then(if (item == tab) Modifier.focusRequester(tabFocus) else Modifier)
                        .onFocusChanged { if (it.isFocused) xRay.tab = item }
                )
            }
        }
        // Up from a card goes to the page's own name: the nearest one would turn the page.
        Box(modifier = Modifier.fillMaxWidth().height(PAGE_HEIGHT).focusProperties { up = tabFocus }) {
            when (tab) {
                XRayTab.CAST -> XRayRow(people, start = people.indexOf(xRay.lastPerson).coerceAtLeast(0), focus = pageFocus) { _, member, modifier ->
                    XRayPersonCard(member, modifier) {
                        xRay.lastPerson = member
                        xRay.person = member
                    }
                }
                XRayTab.SCENES -> {
                    val now = PlayerChapters.indexAt(chapters, positionMs).coerceAtLeast(0)
                    XRayRow(chapters, start = now, focus = pageFocus) { index, chapter, modifier ->
                        XRaySceneCard(index, chapter, playing = index == now, modifier) { onSeekTo(chapter.startMs) }
                    }
                }
                XRayTab.REVIEWS -> XRayRow(extras.reviews, start = 0, focus = pageFocus) { _, review, modifier ->
                    XRayCard(onClick = {}, modifier = modifier.width(360.dp)) {
                        PauseReview(review, maxLines = 6, modifier = Modifier.padding(NuvioTheme.spacing.lg))
                    }
                }
                XRayTab.ABOUT -> XRayAbout(extras, description)
            }
        }
    }
}

/** A row of cards that opens on [start]. */
@Composable
private fun <T> XRayRow(items: List<T>, start: Int, focus: FocusRequester, card: @Composable (Int, T, Modifier) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (start - 1).coerceAtLeast(0))
    LazyRow(
        modifier = Modifier.rowEdgeFade(state),
        state = state,
        contentPadding = PaddingValues(horizontal = NUVIO_TAB_LIFT_ROOM, vertical = NuvioTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.lg)
    ) {
        itemsIndexed(items) { index, item -> card(index, item, if (index == start) Modifier.focusRequester(focus) else Modifier) }
    }
}

@Composable
private fun XRayCard(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    NuvioPlayerCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(NuvioTheme.radii.md),
        fill = skinRestFill(CARD_FILL),
        focusFill = NuvioTheme.colors.TextPrimary.copy(alpha = 0.22f),
        lift = 1.05f
    ) { content() }
}

@Composable
private fun XRayPersonCard(member: MetaCastMember, modifier: Modifier, onClick: () -> Unit) {
    XRayCard(onClick = onClick, modifier = modifier.width(CARD_WIDTH)) {
        XRayPhoto(member.name, member.photo, CARD_WIDTH, 148.dp)
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = NuvioTheme.spacing.sm)) {
            OneLine(member.name, NuvioTheme.colors.TextPrimary)
            OneLine(member.character.orEmpty(), NuvioTheme.colors.TextSecondary)
        }
    }
}

@Composable
private fun OneLine(text: String, color: Color) {
    Text(text = text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** The first letter sits under the photo, so a missing one still looks finished. */
@Composable
private fun XRayPhoto(name: String, photo: String?, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(width, height).background(NuvioTheme.colors.BackgroundCard),
        contentAlignment = Alignment.Center
    ) {
        Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.headlineLarge, color = NuvioTheme.colors.TextTertiary)
        if (!photo.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(photo).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.size(width, height)
            )
        }
    }
}

@Composable
private fun XRaySceneCard(index: Int, chapter: PlayerChapter, playing: Boolean, modifier: Modifier, onClick: () -> Unit) {
    XRayCard(onClick = onClick, modifier = modifier.width(210.dp)) {
        Column(modifier = Modifier.padding(NuvioTheme.spacing.lg)) {
            Text(formatTime(chapter.startMs), style = MaterialTheme.typography.titleLarge, color = NuvioTheme.colors.TextPrimary)
            Text(
                text = chapter.title ?: stringResource(R.string.player_chapter_number, index + 1),
                style = MaterialTheme.typography.bodyMedium,
                color = NuvioTheme.colors.TextPrimary.copy(alpha = 0.88f),
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = NuvioTheme.spacing.sm)
            )
            OneLine(if (playing) stringResource(R.string.xray_scene_now) else "", NuvioTheme.colors.Secondary)
        }
    }
}

@Composable
private fun XRayAbout(extras: PauseScreenExtras, description: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.huge)) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)) {
            extras.ratings?.let { MDBListRatingsRow(ratings = it, order = extras.ratingOrder, iconSize = 20.dp) }
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = description.contentTextDirection()),
                    color = NuvioTheme.colors.TextPrimary.copy(alpha = 0.88f),
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)) {
            extras.facts.forEach { fact ->
                Row {
                    Box(Modifier.width(96.dp)) { OneLine(stringResource(fact.label), NuvioTheme.colors.TextTertiary) }
                    OneLine(fact.value, NuvioTheme.colors.TextPrimary)
                }
            }
        }
    }
}

/** An actor: photo, role, age, life, and what else they are known for. */
@Composable
private fun XRayPerson(member: MetaCastMember, load: suspend (Int) -> PersonDetail?, onBack: () -> Unit) {
    val detail by produceState<PersonDetail?>(null, member) { value = member.tmdbId?.let { load(it) } }
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { backFocus.requestFocusAfterFrames() }
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
        Row {
            XRayPhoto(
                member.name, detail?.profilePhoto ?: member.photo, 150.dp, 225.dp,
                Modifier.clip(RoundedCornerShape(NuvioTheme.radii.md))
            )
            Spacer(Modifier.width(28.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(member.name, style = MaterialTheme.typography.headlineMedium, color = NuvioTheme.colors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                member.character?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = stringResource(R.string.pause_as_character, it),
                        style = MaterialTheme.typography.titleMedium,
                        color = NuvioTheme.colors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                detail?.let { XRayLife(it) }
            }
        }
        detail?.let { XRayKnownFor(it) }
        NuvioTab(
            text = stringResource(R.string.xray_back),
            selected = false,
            onClick = onBack,
            modifier = Modifier.padding(top = NuvioTheme.spacing.lg).focusRequester(backFocus)
        )
    }
}

@Composable
private fun XRayLife(person: PersonDetail) {
    val born = person.birthday?.let { day ->
        val shown = formatDateForDisplay(day) ?: day
        val dates = person.deathday?.let { stringResource(R.string.cast_detail_born_died, shown, formatDateForDisplay(it) ?: it) }
            ?: stringResource(R.string.cast_detail_born, shown)
        val age = calculateAge(day, person.deathday)
        if (age == null) dates else "$dates (${stringResource(R.string.cast_detail_age, age)})"
    }
    val line = listOfNotNull(born, person.placeOfBirth).joinToString(" • ")
    if (line.isNotEmpty()) {
        Text(
            text = line,
            style = MaterialTheme.typography.bodyMedium,
            color = NuvioTheme.colors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = NuvioTheme.spacing.sm)
        )
    }
    person.biography?.let { life ->
        Text(
            text = life,
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = life.contentTextDirection()),
            color = NuvioTheme.colors.TextPrimary.copy(alpha = 0.88f),
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 640.dp).padding(top = NuvioTheme.spacing.md)
        )
    }
}

@Composable
private fun XRayKnownFor(person: PersonDetail) {
    val titles = remember(person) { knownFor(person) }
    if (titles.isEmpty()) return
    Text(
        text = stringResource(R.string.xray_known_for),
        style = MaterialTheme.typography.titleSmall,
        color = NuvioTheme.colors.TextTertiary,
        modifier = Modifier.padding(top = NuvioTheme.spacing.lg, bottom = NuvioTheme.spacing.sm)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)) {
        titles.forEach { XRayPhoto(it.name, it.poster, 80.dp, 120.dp, Modifier.clip(RoundedCornerShape(NuvioTheme.radii.sm))) }
    }
}

private const val KNOWN_FOR = 8

/** The best of their films and shows, a film and a show in turn. */
internal fun knownFor(person: PersonDetail): List<MetaPreview> {
    val films = person.movieCredits
    val shows = person.tvCredits
    return (0 until maxOf(films.size, shows.size)).flatMap { listOfNotNull(films.getOrNull(it), shows.getOrNull(it)) }.take(KNOWN_FOR)
}
