package com.nuvio.tv.livetv.data

import com.nuvio.tv.livetv.model.EpgSource
import com.nuvio.tv.livetv.model.LiveChannel
import java.util.Locale

/**
 * Free public guides for the channels a provider sends no listings for (Settings → Live TV → Fill Missing Guide). Each is
 * for certain countries only, and its channels are matched by [GuideLooseNames] too, because a public guide never uses the
 * provider's ids. They are kept as ordinary EPG sources, so they update, switch off and back up like any other.
 */
internal object GuideHelpers {
    /**
     * One public guide. A guide of several countries says each channel's own in its id ("skysports1.uk"), so [codes] is
     * only what it can be used for (see [entryCodes]).
     */
    data class Helper(val name: String, val url: String, val codes: Set<String>)

    /** A country in the Fill Missing Guide list: how many of its channels have no guide yet. */
    data class Country(val code: String, val channels: Int, val missing: Int, val on: Boolean)

    /** EPGenius's guides, one for each of its playlists (github.com/ferteque/Curated-M3U-Repository). */
    private const val GENIUS = "https://github.com/ferteque/Curated-M3U-Repository/raw/refs/heads/main/epg"
    private const val TALK = "https://raw.githubusercontent.com/acidjesuz/EPGTalk/master/"
    private const val SHARE = "https://epgshare01.online/epgshare01/epg_ripper_"

    private fun share(code: String, vararg files: String) = files.map { Helper("Public Guide ${it.trimEnd { c -> c.isDigit() }}", "$SHARE$it.xml.gz", setOf(code)) }

    val ALL: List<Helper> = listOf(
        // "GanjaRelease | Strong 8K": the widest, and made for Strong 8K's own channel names. First, so it wins a tie.
        Helper("EPGenius", GENIUS + "6.xml.gz", setOf("us", "uk", "ca", "au", "nz", "ie")),
        Helper("EPGenius Germany", GENIUS + "38.xml.gz", setOf("de")),
        Helper("Public Guide US", TALK + "US_guide.xml.gz", setOf("us")),
        Helper("Public Guide US Locals", TALK + "US_local_guide.xml.gz", setOf("us")),
        Helper("Public Guide US Sports", SHARE + "US_SPORTS1.xml.gz", setOf("us")),
        Helper("Public Guide UK", TALK + "UK_guide.xml.gz", setOf("uk", "ie")),
        Helper("Public Guide Latino", TALK + "Latino_guide.xml.gz", setOf("lat", "mx"))
    ) + share("ca", "CA2") + share("ie", "IE1") + share("mx", "MX1") +
        listOf("au", "at", "ba", "bg", "ch", "cz", "de", "dk", "es", "fi", "fr", "gr", "hr", "hu", "il", "it", "lt", "lv", "nl", "no", "nz", "pl", "pt", "rs", "se", "sk", "ua", "za")
            .flatMap { share(it, it.uppercase() + "1") } +
        share("be", "BE2") + share("br", "BR1", "BR2") + share("in", "IN1", "IN4") + share("ro", "RO1", "RO2") + share("tr", "TR1", "TR3")

    val CODES: Set<String> = ALL.flatMapTo(HashSet()) { it.codes }

    fun forCode(code: String): List<Helper> = ALL.filter { code in it.codes }

    private fun bare(url: String) = url.trim().substringAfter("://").lowercase()
    private val byUrl = ALL.associateBy { bare(it.url) }
    private val shareFile = Regex("""epg_ripper_([a-z]{2})(?:\d|_)""")

    /** The countries a guide link is for, when it is one of the public guides (added here or by hand); null for any other. */
    fun codesOf(url: String): Set<String>? {
        val link = bare(url)
        byUrl[link]?.let { return it.codes }
        if ("epgshare01" !in link) return null
        return shareFile.find(link)?.groupValues?.get(1)?.takeIf { it in CODES }?.let { setOf(it) }
    }

    private val idCountry = Regex("""\.([a-z]{2,4})(?:[\d_.].*)?$""")
    private val leagues = mapOf("mlb" to "us", "nba" to "us", "nhl" to "us", "nfl" to "us", "wnba" to "us", "epl" to "uk", "efl" to "uk", "spfl" to "uk", "plex" to "us")

    /**
     * The countries one channel of a public guide for [guide] can be matched in: the one its id or name says. A guide of
     * several countries that doesn't say means the first (an unmarked "The Conners" is American). Empty: another country's.
     */
    fun entryCodes(id: String, names: List<String>, guide: Set<String>): Set<String> {
        if (guide.size == 1) return guide
        val said = idCountry.find(id.lowercase())?.groupValues?.get(1)?.let { leagues[it] ?: it }?.takeIf { it.length == 2 && it != "gr" || it in CODES }
            ?: names.firstNotNullOfOrNull { codeIn(it) }
        return when (said) {
            null -> setOf(guide.first())
            // One guide of British channels serves Ireland too.
            "uk", "ie" -> guide intersect setOf("uk", "ie")
            "lat", "mx" -> guide intersect setOf("lat", "mx")
            else -> guide intersect setOf(said)
        }
    }

    /**
     * The names of a public guide's channel that can be believed. EPGenius adds every name its playlists use a guide channel
     * for ("Usa Network" on ACC Network's), so only the first is the channel's own, with its id; its "dummy" channels only
     * repeat their name as a show. Null: not a channel to match.
     */
    fun ownNames(url: String, id: String, names: List<String>): List<String>? {
        if (!bare(url).startsWith(bare(GENIUS))) return names
        if (id.startsWith("dummy-") || id.startsWith("event-")) return null
        return names.take(1) + listOfNotNull(id.substringBefore('.').takeIf { "plus" !in id && it.length > 3 && it.any(Char::isLetter) && '-' !in it })
    }

    fun isOn(code: String, sources: List<EpgSource>): Boolean {
        val have = sources.mapTo(HashSet()) { bare(it.url) }
        return forCode(code).any { bare(it.url) in have }
    }

    /** What to add and take away so that exactly the countries [on] have their public guides. */
    fun changes(on: Set<String>, sources: List<EpgSource>): Pair<List<Helper>, List<EpgSource>> {
        val have = sources.mapTo(HashSet()) { bare(it.url) }
        val add = ALL.filter { h -> h.codes.any { it in on } && bare(h.url) !in have }
        val remove = sources.filter { s -> byUrl[bare(s.url)]?.let { h -> h.codes.none { it in on } } == true }
        return add to remove
    }

    private val tag = Regex("""^[^\p{L}\p{N}]*([A-Za-z]{2,5})\s*[^\p{L}\p{N}\s.&'+]""")
    private val spelled = mapOf("usa" to "us", "gb" to "uk", "eng" to "uk", "can" to "ca", "aus" to "au", "mex" to "mx", "latin" to "lat", "la" to "lat", "ger" to "de", "fra" to "fr", "ita" to "it", "esp" to "es", "irl" to "ie")

    private fun codeIn(text: String): String? =
        tag.find(text)?.groupValues?.get(1)?.lowercase()?.let { spelled[it] ?: it }?.takeIf { it in CODES }

    /** The country a channel says it is from ("US| ESPN", or its group "UK | SPORTS"); null when it names none. */
    fun codeOf(c: LiveChannel): String? = codeIn(c.name) ?: codeIn(c.group)

    /** Channels that name no country count as from where the TV is. */
    fun home(locale: Locale = Locale.getDefault()): String? = locale.country.lowercase().let { spelled[it] ?: it }.takeIf { it in CODES }

    /** The countries of [channels] that have a public guide: those with the most channels lacking a guide first. */
    fun countries(channels: List<LiveChannel>, hasGuide: (LiveChannel) -> Boolean, sources: List<EpgSource>, home: String? = home()): List<Country> {
        val count = HashMap<String, IntArray>()
        channels.forEach { c ->
            val code = codeOf(c) ?: home ?: return@forEach
            val n = count.getOrPut(code) { IntArray(2) }
            n[0]++
            if (!hasGuide(c)) n[1]++
        }
        return count.map { (code, n) -> Country(code, n[0], n[1], isOn(code, sources)) }
            .sortedWith(compareByDescending<Country> { it.on }.thenByDescending { it.code == home }.thenByDescending { it.missing }.thenBy { it.code })
    }
}

/** The playlist's channels by country and [GuideLooseNames] name, for the public guides ([GuideHelpers]) only. */
internal class GuideLooseIndex(channels: List<LiveChannel>, private val home: String? = GuideHelpers.home()) {
    private val byKey = HashMap<String, MutableList<LiveChannel>>()

    init {
        channels.forEach { c ->
            val code = codeOf(c) ?: return@forEach
            GuideLooseNames.keys(c.name).forEach { byKey.getOrPut("$code:$it") { ArrayList(1) } += c }
        }
    }

    private fun codeOf(c: LiveChannel) = GuideHelpers.codeOf(c) ?: home

    /** The channels that one of a guide channel's [names] could be, in the guide's own countries [codes]. */
    fun find(names: List<String>, codes: Set<String>): List<LiveChannel> {
        val keys = names.flatMapTo(LinkedHashSet()) { GuideLooseNames.keys(it) }
        return keys.flatMap { key -> codes.flatMap { byKey["$it:$key"].orEmpty() } }.distinct()
    }

    /** [list] without the channels of other countries than a public guide's [codes]. */
    fun only(list: Collection<LiveChannel>, codes: Set<String>): Collection<LiveChannel> = list.filter { codeOf(it) in codes }
}

/** Fill Missing Guide's list: the countries of the channels shown, and how many have no guide. */
internal fun LiveTvRepository.guideCountries(sources: List<EpgSource>, overrides: Set<String>): List<GuideHelpers.Country> {
    val matched = autoMatches.value
    return GuideHelpers.countries(channels.value, { it.key in matched || it.key in overrides }, sources)
}
