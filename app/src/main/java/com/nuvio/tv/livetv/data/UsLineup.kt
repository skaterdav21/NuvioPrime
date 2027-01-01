package com.nuvio.tv.livetv.data

import com.nuvio.tv.livetv.model.LiveChannel
import java.util.TimeZone

/**
 * The guide's USA Channels page: what a cable box shows, out of a provider's thousands. One row for each channel in
 * [NATIONAL], in a cable guide's order, after one city's own ABC, CBS, NBC and so on. Names are read by [GuideLooseNames],
 * so "US ★ ESPN FHD", "ESPN 1 (US)" and "US| ESPN HEVC" are one row, showing the best of them. Everything else a playlist
 * has stays in its own groups.
 */
internal object UsLineup {
    /** Fewer than this many found isn't an American playlist, so there's no page. */
    const val MIN_ROWS = 12

    /** Shown name, then other names the same channel goes by. */
    private val NATIONAL: List<List<String>> = listOf(
        // Sports
        "ESPN", "ESPN2", "ESPNU", "ESPNEWS", "FS1", "FS2", "NFL Network", "NFL RedZone", "NBA TV", "MLB Network", "NHL Network", "Golf Channel",
        "Tennis Channel|Tennis", "CBS Sports Network", "NBCSN|NBC Sports Network", "Big Ten Network", "SEC Network", "ACC Network", "beIN Sports", "Willow",
        // News
        "CNN", "Fox News", "MS NOW", "CNBC", "Fox Business", "HLN|Headline News", "NewsNation", "Newsmax|Newsmax TV", "Bloomberg|Bloomberg TV|Bloomberg Television",
        "BBC News|BBC World News|BBC World", "The Weather Channel", "C-SPAN", "C-SPAN 2",
        // Entertainment
        "TNT", "TBS", "USA Network", "FX", "FXX", "AMC", "A&E", "Bravo|Bravo TV", "E!|E Entertainment|E! Entertainment|E! Entertainment Television|E Entertainment Television",
        "Syfy", "Paramount Network", "Comedy Central", "truTV|Tru TV", "Freeform|ABC Family", "BBC America", "IFC", "SundanceTV", "WE tv",
        "Lifetime|Lifetime TV", "Hallmark Channel|Hallmark", "Hallmark Mystery|Hallmark Movies & Mysteries|Hallmark Movies and Mysteries|Hallmark Movies Mysteries",
        "Hallmark Family|Hallmark Drama", "OWN", "Oxygen", "BET", "VH1|VH 1", "MTV", "CMT|Country Music Television", "TV Land|TVLand", "Game Show Network",
        "ION|ION Television", "Pop TV|Pop", "TV One", "Bounce TV|Bounce", "Grit|Grit TV", "MeTV|Me TV", "Cozi TV|Cozi", "Laff|Laff TV", "Court TV", "Great American Family|GAC Family|GAC",
        "UPtv|UP TV", "INSP", "Reelz|ReelzChannel", "Ovation|Ovation TV",
        // Discovery and home
        "Discovery Channel", "TLC", "HGTV", "Food Network", "Magnolia Network|Magnolia|DIY Network|DIY", "Cooking Channel", "Travel Channel", "Animal Planet",
        "Investigation Discovery", "Science Channel", "History", "National Geographic", "Nat Geo Wild", "Smithsonian Channel|Smithsonian",
        "American Heroes Channel|AHC", "Destination America", "MotorTrend", "Vice TV|Vice|Viceland", "FYI|FYI TV", "Military History|Military History Channel", "Crime & Investigation|Crime and Investigation Network|CI",
        "Outdoor Channel", "Sportsman Channel", "RFD-TV|RFD",
        // Kids
        "Disney Channel", "Disney Junior", "Disney XD", "Nickelodeon", "Nick Jr.", "Nicktoons", "TeenNick", "Cartoon Network", "Boomerang", "PBS Kids", "Universal Kids",
        // Movies
        "TCM", "FXM|FX Movie Channel|FX Movies|FXM Movies", "HBO", "HBO 2", "HBO Comedy", "HBO Signature", "HBO Zone", "HBO Family", "HBO Latino", "Cinemax", "MoreMax|More Max", "ActionMax|Action Max",
        "ThrillerMax|Thriller Max", "Showtime", "Showtime 2", "Showtime Extreme", "Showtime Showcase", "Starz", "Starz Edge", "Starz Comedy", "Starz Kids & Family|Starz Kids and Family", "Starz Encore|Encore",
        "Starz Encore Action|Encore Action", "Starz Encore Classic|Encore Classic", "Starz Encore Westerns|Encore Westerns", "MGM+", "MGM+ Hits", "The Movie Channel|TMC", "Flix",
        // Spanish
        "Galavisión|Galavision", "Universo|NBC Universo", "TUDN", "ESPN Deportes", "FOX Deportes",
    ).map { it.split('|') }

    /** A city's own sports channels, shown only with that city's stations. */
    private val REGIONAL: Map<String, List<List<String>>> = mapOf(
        "los angeles" to listOf("Spectrum SportsNet|Spectrum SportsNet Lakers", "SportsNet LA|Spectrum SportsNet LA|Spectrum SportsNet LA Dodgers|SportsNet LA Dodgers", "FanDuel Sports Network SoCal|Bally Sports SoCal", "FanDuel Sports Network West|Bally Sports West"),
        "san diego" to listOf("Spectrum SportsNet|Spectrum SportsNet Lakers", "FanDuel Sports Network San Diego|Bally Sports San Diego"),
        "san francisco" to listOf("NBC Sports Bay Area", "NBC Sports California"),
        "new york" to listOf("YES Network|YES", "SNY|SportsNet New York", "MSG|MSG Network", "MSG Sportsnet|MSG Plus|MSG+"),
        "chicago" to listOf("Chicago Sports Network|CHSN|NBC Sports Chicago", "Marquee Sports Network|Marquee"),
        "boston" to listOf("NESN", "NBC Sports Boston"),
        "philadelphia" to listOf("NBC Sports Philadelphia"),
        "washington" to listOf("Monumental Sports Network|NBC Sports Washington", "MASN"),
        "houston" to listOf("Space City Home Network|AT&T SportsNet Southwest"),
        "seattle" to listOf("ROOT Sports Northwest|ROOT Sports"),
        "denver" to listOf("Altitude|Altitude Sports"),
        "pittsburgh" to listOf("SportsNet Pittsburgh|AT&T SportsNet Pittsburgh"),
        "detroit" to listOf("FanDuel Sports Network Detroit|Bally Sports Detroit"),
    ).mapValues { (_, list) -> list.map { it.split('|') } }

    /** A city's stations, in this order. */
    private val NETWORKS = listOf("abc" to "ABC", "cbs" to "CBS", "nbc" to "NBC", "fox" to "FOX", "cw" to "The CW", "pbs" to "PBS", "mynetworktv" to "MyNetworkTV", "univision" to "Univision", "telemundo" to "Telemundo", "unimas" to "UniMás")

    /** Stations named only by their call sign. */
    private val CALL_SIGNS: Map<String, Pair<String, String>> = buildMap {
        fun city(name: String, vararg stations: Pair<String, String>) = stations.forEach { (call, network) -> put(call, name to network) }
        city("new york", "wabc" to "abc", "wcbs" to "cbs", "wnbc" to "nbc", "wnyw" to "fox", "wpix" to "cw", "wnet" to "pbs")
        city("los angeles", "kabc" to "abc", "kcbs" to "cbs", "knbc" to "nbc", "kttv" to "fox", "ktla" to "cw", "kcet" to "pbs", "kmex" to "univision", "kvea" to "telemundo")
        city("chicago", "wbbm" to "cbs", "wmaq" to "nbc", "wfld" to "fox", "wttw" to "pbs")
        city("philadelphia", "wpvi" to "abc", "wcau" to "nbc", "wtxf" to "fox", "whyy" to "pbs")
        city("dallas fort worth", "wfaa" to "abc", "ktvt" to "cbs", "kxas" to "nbc", "kdfw" to "fox", "kdaf" to "cw", "kera" to "pbs")
        city("san francisco", "kpix" to "cbs", "kntv" to "nbc", "ktvu" to "fox", "kqed" to "pbs")
        city("washington", "wjla" to "abc", "wusa" to "cbs", "wttg" to "fox", "weta" to "pbs")
        city("houston", "ktrk" to "abc", "khou" to "cbs", "kprc" to "nbc", "kriv" to "fox", "kiah" to "cw")
        city("boston", "wcvb" to "abc", "wbts" to "nbc", "wfxt" to "fox", "wgbh" to "pbs")
        city("atlanta", "wxia" to "nbc", "waga" to "fox")
        city("phoenix", "knxv" to "abc", "kpho" to "cbs", "kpnx" to "nbc", "ksaz" to "fox", "kaet" to "pbs")
        city("seattle", "komo" to "abc", "kiro" to "cbs", "kcpq" to "fox", "kcts" to "pbs")
        city("san diego", "kgtv" to "abc", "kfmb" to "cbs", "knsd" to "nbc", "kswb" to "fox", "kpbs" to "pbs")
        city("denver", "kmgh" to "abc", "kcnc" to "cbs", "kusa" to "nbc", "kdvr" to "fox", "kwgn" to "cw")
        city("detroit", "wxyz" to "abc", "wdiv" to "nbc", "wjbk" to "fox")
        city("miami", "wfor" to "cbs", "wtvj" to "nbc", "wsvn" to "fox")
    }

    /** Whose stations to start with, by the TV's time zone: the first of these the playlist has. */
    private val ZONE_CITIES = mapOf(
        "America/Los_Angeles" to listOf("los angeles", "san francisco", "san diego", "seattle", "sacramento", "portland", "las vegas"),
        "America/Denver" to listOf("denver", "salt lake city", "albuquerque"),
        "America/Phoenix" to listOf("phoenix", "tucson"),
        "America/Chicago" to listOf("chicago", "dallas fort worth", "houston", "minneapolis st paul", "st louis"),
        "America/Detroit" to listOf("detroit"),
        "America/New_York" to listOf("new york", "philadelphia", "boston", "washington", "atlanta", "miami"),
    )

    /** One playlist channel's place: [slot] in the national list, or [network] of [city]; [quality] is lower for the better picture. */
    class Feed(val slot: Int, val city: String?, val network: Int, val quality: Int)

    /** Every channel of a playlist that belongs on the page. [size] is the channel list's it was read from. */
    class Index(val size: Int, val feeds: Map<String, Feed>) {
        /** Cities with at least three stations in the playlist, by name. */
        val cities: List<String> = feeds.values.filter { it.city != null && it.slot < 0 }.groupBy { it.city!! }
            .filter { (_, f) -> f.distinctBy { it.network }.size >= 3 }.keys.sorted()

        /** The city whose stations are shown: the [chosen] one, or the one that fits the TV's time zone. */
        fun city(chosen: String, zone: String = TimeZone.getDefault().id): String? =
            chosen.takeIf { it in cities } ?: ZONE_CITIES[zone]?.firstOrNull { it in cities }
                ?: ZONE_CITIES.getValue("America/New_York").firstOrNull { it in cities } ?: cities.firstOrNull()
    }

    /** What the guide needs to draw the page: the [index] and which of its channels have listings ([guided]). */
    class View(val index: Index, val guided: Set<String>)

    /** The page: its channels in order, and for every feed of them the one that is shown ([rowOf]). */
    class Page(val channels: List<LiveChannel>, val rowOf: Map<String, String>)

    val NONE = Index(0, emptyMap())

    private val regionalSlots = REGIONAL.values.flatten().distinct()
    private val slots: Map<String, Int> = buildMap {
        (NATIONAL + regionalSlots).forEachIndexed { i, names -> names.forEach { n -> GuideLooseNames.keys(n).forEach { putIfAbsent(it, i) } } }
    }
    private val regionalCities: Map<Int, Set<String>> = regionalSlots.withIndex().associate { (i, names) ->
        NATIONAL.size + i to REGIONAL.filterValues { names in it }.keys
    }
    private val justE = Regex("""(?:^|[^\p{L}&])E!""")
    /** A label in front of a name, for the two-letter countries the public guides don't cover ("AR| CNN"). */
    private val label = Regex("""^[^\p{L}\p{N}]*([A-Za-z]{2,3})\s*[|:★❖✦\])]""")
    private val notCountries = setOf("vip", "sat", "uhd", "fhd", "hd", "sd", "raw", "new", "tv")
    private val tags = Regex("""\b(f?hd|uhd|4k|8k|sd|lq|low|raw|backup|bkup|bk|alt|hevc|h\s?265|\d{2,3}\s?fps)\b""")

    private fun isAmerican(c: LiveChannel, home: String?): Boolean {
        GuideHelpers.codeOf(c)?.let { return it == "us" }
        val said = label.find(c.name)?.groupValues?.get(1)?.lowercase()
        return home == "us" && (said == null || said == "us" || said in notCountries)
    }

    /** HD is what every box plays well: first Full HD, then HD, then 4K; a raw or spare feed only when there's nothing else. */
    private fun quality(name: String): Int {
        val said = tags.findAll(com.nuvio.tv.livetv.ui.ChannelNameSort.foldFancy(name).lowercase()).map { it.value }.toSet()
        val picture = when {
            "fhd" in said -> 0
            "hd" in said -> 1
            "4k" in said || "uhd" in said -> 3
            "sd" in said || "lq" in said || "low" in said -> 5
            else -> 2
        }
        return picture + (if ("8k" in said) 4 else 0) + (if (said.any { it == "raw" || it == "backup" || it == "bkup" || it == "bk" || it == "alt" }) 6 else 0)
    }

    /** Reads [channels]' own names (before any renaming). Once per playlist load: it goes through every channel. */
    fun index(channels: List<LiveChannel>, home: String? = GuideHelpers.home()): Index {
        val feeds = HashMap<String, Feed>()
        for (c in channels) {
            if (!isAmerican(c, home)) continue
            val keys = GuideLooseNames.keys(c.name)
            val station = keys.firstNotNullOfOrNull { k ->
                if (k.startsWith("local:")) k.split(':', limit = 3).let { it[2] to it[1] } else if (k.startsWith("call:")) CALL_SIGNS[k.substring(5)] else null
            }
            val network = station?.let { s -> NETWORKS.indexOfFirst { it.first == s.second } } ?: -1
            val slot = keys.firstNotNullOfOrNull { slots[it] } ?: if (keys.isEmpty() && justE.containsMatchIn(c.name)) slots.getValue("eentertainment") else -1
            if (network >= 0) feeds[c.key] = Feed(-1, station!!.first, network, quality(c.name))
            else if (slot >= 0) feeds[c.key] = Feed(slot, null, -1, quality(c.name))
        }
        return Index(channels.size, feeds)
    }

    /**
     * The page from the channels you can see. Each row is its channel's best feed: one with listings first, then the better
     * picture. Once any listings are in, channels without them go last. Your own [renamed] channels keep your names.
     */
    fun page(visible: List<LiveChannel>, view: View, chosenCity: String, renamed: Set<String> = emptySet(), zone: String = TimeZone.getDefault().id): Page {
        val city = view.index.city(chosenCity, zone)
        val rows = HashMap<Int, MutableList<LiveChannel>>()
        for (c in visible) {
            val f = view.index.feeds[c.key] ?: continue
            val at = when {
                f.slot < 0 -> if (f.city == city) f.network else continue
                f.slot >= NATIONAL.size -> if (city in regionalCities.getValue(f.slot)) NETWORKS.size + f.slot - NATIONAL.size else continue
                else -> NETWORKS.size + regionalSlots.size + f.slot
            }
            rows.getOrPut(at) { ArrayList(2) } += c
        }
        val rowOf = HashMap<String, String>()
        val shown = rows.entries.sortedBy { it.key }.map { (at, feeds) ->
            val best = feeds.minWith(compareBy({ it.key !in view.guided }, { view.index.feeds.getValue(it.key).quality }))
            feeds.forEach { rowOf[it.key] = best.key }
            if (best.key in renamed) best else best.copy(name = nameOf(at))
        }
        if (shown.size < MIN_ROWS) return Page(emptyList(), emptyMap())
        val ordered = if (view.guided.isEmpty()) shown else shown.partition { it.key in view.guided }.let { it.first + it.second }
        return Page(ordered.mapIndexed { i, c -> c.copy(number = i + 1) }, rowOf)
    }

    private fun nameOf(at: Int): String = when {
        at < NETWORKS.size -> NETWORKS[at].second
        at < NETWORKS.size + regionalSlots.size -> regionalSlots[at - NETWORKS.size].first()
        else -> NATIONAL[at - NETWORKS.size - regionalSlots.size].first()
    }

    /** "los angeles" → "Los Angeles". */
    fun cityName(city: String): String = city.split(' ').joinToString(" ") { w -> w.replaceFirstChar(Char::uppercaseChar) }
}
