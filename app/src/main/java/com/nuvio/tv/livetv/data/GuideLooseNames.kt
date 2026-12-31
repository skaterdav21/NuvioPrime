package com.nuvio.tv.livetv.data

/**
 * A second, looser way of reading a channel's name, for public guides (GuideHelpers): their ids never match a provider's,
 * and their names differ in small ways ("Comedy Central East HD" for "US| COMEDY CENTRAL", "Cable News Network" for CNN,
 * "ABC New York" for "US| ABC 7 NEW YORK WABC"). Two names are the same channel when their [key]s are equal. It is only
 * used where an id or the exact name found nothing better, and never across countries.
 *
 * What makes two channels different always stays: numbers, West feeds, +1 feeds, and the words of the name.
 */
internal object GuideLooseNames {
    private val brackets = Regex("""\[([^\]]*)]|\(([^)]*)\)""")
    private val tag = Regex("""^\W*(?:[a-z]{2}|usa|can|aus|lat|nz)\s*(?:[|:\-/]|\]|\)|[^\p{L}\p{N}\s])+\s*""")
    /** Where a feed comes from, in front of the name: "VIP ★ ESPN", "PRIME| BBC EARTH". */
    private val feed = Regex("""^\W*(?:vip|prime|sat|tubi|joyn|play\+|skygo|uhd|[48]k)\s*[|:★❖✦]\s*""")
    private val quality = Regex(
        """\b(?:u?f?hd\d*|uhd|hdr\d*|sd|hq|lq|[48]k|hevc|h\s?26[45]|x26[45]|\d{3,4}p|\d{2,3}\s?fps|dolby|vision|raw|vip|backup|bkup|bk|alt|low|ultra|multi|sub|dual|audio|stream|feed)\b"""
    )
    private val callSign = Regex("""\b([kw][a-z]{3})(?:[- ]?(?:tv|dt|ld|cd|hd))?\d*\b""")
    private val channelNumber = Regex("""\b\d{1,2}(?:\.\d)?\b""")
    private val networks = listOf("abc", "cbs", "nbc", "fox", "cw", "pbs", "univision", "telemundo", "ion", "mynetworktv", "unimas")
    private val states = setOf(
        "al", "ak", "az", "ar", "ca", "co", "ct", "de", "fl", "ga", "hi", "id", "il", "in", "ia", "ks", "ky", "la", "me", "md", "ma", "mi", "mn", "ms",
        "mo", "mt", "ne", "nv", "nh", "nj", "nm", "ny", "nc", "nd", "oh", "ok", "or", "pa", "ri", "sc", "sd", "tn", "tx", "ut", "vt", "va", "wa", "wv", "wi", "wy", "dc"
    )
    /** Words that national channels carry after a network's name: "FOX News", not FOX in a city called News. */
    private val notCities = setOf(
        "news", "sports", "sport", "business", "weather", "soccer", "deportes", "movies", "family", "life", "nation", "network", "channel", "golf", "now",
        "universo", "kids", "plus", "east", "west", "pacific", "1", "2", "3", "one", "two", "live", "247", "24", "stream", "reality", "gold", "spark", "comedy", "xtra", "music", "crime"
    )
    private val cityNames = mapOf(
        "nyc" to "new york", "ny" to "new york", "la" to "los angeles", "sf" to "san francisco", "dc" to "washington", "washington dc" to "washington", "philly" to "philadelphia",
        "saint louis" to "st louis", "minneapolis" to "minneapolis st paul", "dallas" to "dallas fort worth", "dallas fortworth" to "dallas fort worth", "dallas ft worth" to "dallas fort worth", "tampa" to "tampa bay"
    )
    private val numberWords = mapOf("one" to "1", "two" to "2", "three" to "3", "four" to "4", "five" to "5", "six" to "6")
    private val noise = setOf("the", "channel", "network", "tv", "television", "east", "eastern", "us", "usa", "uk", "hd", "official")

    /** Names that share no words, after quality and country are gone. Both sides are read through it. */
    private val sameChannel: Map<String, String> = buildMap {
        fun same(vararg names: String) = names.drop(1).forEach { put(it, names[0]) }
        same("cnn", "cable news network", "cnn us", "cnn usa")
        same("cnn international", "cnni", "cnn intl")
        same("oxygen", "oxygen true crime")
        same("own", "oprah winfrey network", "own oprah winfrey network", "oprah")
        same("fs1", "fox sports 1", "fox sports one", "fs 1")
        same("fs2", "fox sports 2", "fox sports two", "fs 2")
        same("cbs sports network", "cbssn", "cbs sports")
        same("espn", "espn 1", "espn1")
        same("espn2", "espn 2")
        same("espnu", "espn u", "espn university")
        same("espnews", "espn news", "espnnews")
        same("sec network", "secn", "sec")
        same("acc network", "accn", "acc")
        same("big ten network", "btn", "big 10 network", "big 10", "big ten")
        same("nfl redzone", "nfl red zone", "redzone", "red zone")
        same("golf", "nbc golf", "golf channel", "nbc golf channel", "the golf channel")
        same("fox news", "fox news channel", "fnc")
        same("fox business", "fox business network", "fbn")
        same("msnbc", "ms now", "msnow", "msnbc now")
        same("a and e", "ae", "aande", "a e", "arts and entertainment")
        same("amc", "american movie classics")
        same("tcm", "turner classic movies")
        same("tbs", "tbs superstation", "turner broadcasting system")
        same("tnt", "turner network television", "tnt us")
        same("tlc", "the learning channel")
        same("hgtv", "home and garden television", "home and garden")
        same("bet", "black entertainment television")
        same("syfy", "sci fi", "sci fi channel", "syfy universal")
        same("nat geo", "national geographic", "national geographic channel", "natgeo", "nat geographic")
        same("nat geo wild", "national geographic wild", "natgeo wild", "nat geo wild hd")
        same("investigation discovery", "id", "investigation discovery id", "id investigation discovery", "discovery id")
        same("discovery science", "science", "science channel")
        same("motortrend", "motor trend", "velocity", "discovery velocity")
        same("history", "history channel", "the history channel")
        same("game show network", "gsn")
        same("usa network", "usa", "usa east", "usa network east")
        same("disney", "disney channel", "disney channel east")
        same("disney junior", "disney jr", "disney jnr")
        same("nickelodeon", "nick")
        same("nick junior", "nick jr", "nickjr")
        same("teennick", "teen nick")
        same("nicktoons", "nick toons")
        same("cartoon network", "cartoon", "cn")
        same("boomerang", "boomerang us")
        same("paramount", "paramount network", "spike", "spike tv")
        same("showtime", "sho", "showtime east", "paramount plus with showtime", "paramount plus showtime")
        same("showtime 2", "sho 2", "sho2")
        same("showtime extreme", "sho extreme", "showtime xtreme")
        same("showtime showcase", "sho showcase", "sho case", "showcase showtime")
        same("showtime next", "sho next")
        same("showtime women", "sho women")
        same("mgm plus", "epix", "mgm plus east")
        same("mgm plus hits", "epix 2", "mgm plus 2")
        same("cinemax", "max east", "cinemax east")
        same("hbo 2", "hbo2", "hbo hits")
        same("weather", "the weather channel", "weather channel", "twc")
        same("canada weather", "weather network", "the weather network")
        same("we tv", "we", "women's entertainment")
        same("ifc", "independent film channel")
        same("sundance", "sundance tv", "sundancetv")
        same("tudn", "univision deportes", "tudn univision")
        same("bein sports", "bein sport", "bein sports 1", "bein sports english")
        same("willow", "willow tv", "willow cricket")
        same("newsnation", "news nation", "wgn america")
        same("oan", "one america news", "one america news network", "oann")
        same("c span", "cspan", "c span 1")
        same("c span 2", "cspan 2", "cspan2")
        same("bbc 1", "bbc1", "bbc one", "bbc one london", "bbc 1 london", "bbc1 london")
        same("bbc 2", "bbc2", "bbc two", "bbc two england")
        same("bbc 4", "bbc4")
        same("itv 1", "itv", "itv1")
        same("itv 2", "itv2")
        same("itv 3", "itv3")
        same("itv 4", "itv4")
        same("channel 4", "ch4", "c4", "4")
        same("channel 5", "ch5", "c5", "5")
        same("tnt sports 1", "bt sport 1", "bt sports 1")
        same("tnt sports 2", "bt sport 2", "bt sports 2")
        same("tnt sports 3", "bt sport 3", "bt sports 3")
        same("tnt sports 4", "bt sport 4", "bt sports 4")
        same("sky sports premier league", "sky sports pl", "sky sports epl")
        same("sky sports f1", "sky sports formula 1", "sky sports f 1")
        same("sky max", "sky one", "sky showcase max")
        same("u and gold", "gold", "uktv gold")
        same("sky sports main event", "sky sports main")
        same("u and dave", "dave")
        same("u and drama", "drama")
        same("u and yesterday", "yesterday")
        same("u and w", "w")
    }

    private val knownNames = sameChannel.values.toSet()
    /** Regional sports channels under the names they had before. */
    private val OLD_BRANDS = listOf("bally sports" to "fanduel sports network", "fox sports net" to "fanduel sports network", "bs " to "fanduel sports network ", "att sportsnet" to "sportsnet", "nbcsn " to "nbc sports ")

    /**
     * What to compare [name] by; empty when too little of it is left to be sure. A local station reads as its network and city, or its call sign: "local:abc:new york", "call:wabc".
     */
    fun keys(name: String): List<String> {
        var text = (if (name.all { it.code < 0x80 }) name else com.nuvio.tv.livetv.ui.ChannelNameSort.foldFancy(name)).lowercase().trim()
        repeat(2) { text = tag.replaceFirst(feed.replaceFirst(text, ""), "") }
        text = text.replace("+1", " plus1 ").replace("+", " plus ").replace("&", " and ").replace("'", "")
        val noted = brackets.findAll(text).joinToString(" ") { it.groupValues[1] + it.groupValues[2] }
        text = brackets.replace(text) { m ->
            val note = m.groupValues[1] + m.groupValues[2]
            // The notes that make it another channel stay: a West feed, a +1.
            when {
                note.trim() == "w" || "west" in note || "pacific" in note -> " west "
                "plus1" in note -> " plus1 "
                else -> " "
            }
        }
        val words = quality.replace(text, " ").split(NOT_WORD).filter { it.isNotEmpty() }.map { if (it == "pacific" || it == "western") "west" else it }
        if (words.isEmpty()) return emptyList()
        station(words, noted)?.let { return it }

        val plain = words.joinToString(" ")
        val spoken = plain.removePrefix("the ").replace(" plus1", "").replace(" west", "").trim()
        val apart = (if (" plus1" in " $plain") "+1" else "") + (if (" west" in " $plain") "+west" else "")
        val renamed = OLD_BRANDS.fold(spoken) { name, (old, new) -> if (name.startsWith(old)) new + name.removePrefix(old) else name }
        val known = sameChannel[renamed] ?: sameChannel[renamed.removeSuffix(" east")] ?: renamed
        val kept = known.split(' ').map { numberWords[it] ?: it }.filter { it !in noise }
        val short = kept.joinToString("")
        // Nothing but common words ("TV One", "The Channel"): compared whole.
        val key = if (short.length >= 3 || short.length == 2 && known in knownNames) short else known.replace(" ", "")
        return if (key.length < 2) emptyList() else listOf(key + apart)
    }

    /** A US local station: a network's name, and what is left after its number and call sign is a place. */
    private fun station(words: List<String>, noted: String): List<String>? {
        val rest = (words + noted.split(NOT_WORD).filter { it.isNotEmpty() })
        val network = networks.firstOrNull { it in words } ?: return null
        val sign = callSign.findAll(rest.joinToString(" ")).map { it.groupValues[1] }.firstOrNull { it !in CALL_LIKE }
        val place = words.filterNot { it == network || channelNumber.matches(it) || callSign.matches(it) && it.take(4) !in CALL_LIKE || it == "affiliate" || it == "local" || it == "locals" }
            // "FOX [Birmingham]"
            .ifEmpty { if (words.any { channelNumber.matches(it) }) emptyList() else noted.split(NOT_WORD).filter { it.length > 1 && it !in noise && !callSign.matches(it) && !quality.matches(it) } }
            .let { w -> if (w.size < 2) w else if (w.first() == "news") w.drop(1) else if (w.last() == "news") w.dropLast(1) else w } // "FOX News Detroit" is Detroit's FOX station
        if (sign == null && (place.isEmpty() || place.any { it in notCities })) return null
        val city = place.joinToString(" ").let { p -> cityNames[p] ?: p.split(' ').let { w -> if (w.size > 1 && w.last() in states) w.dropLast(1).joinToString(" ") else p }.let { cityNames[it] ?: it } }
        return listOfNotNull(sign?.let { "call:$it" }, city.takeIf { it.length > 2 && place.none { w -> w in notCities } }?.let { "local:$network:$it" }).ifEmpty { null }
    }

    /** Words that only look like a call sign. */
    private val CALL_LIKE = setOf("wild", "west", "with", "word", "wwe", "kids", "king", "know", "wine", "work", "wrap", "weat", "worl", "wome", "will", "wash", "wich", "wilm", "wico", "kans", "knox", "kala", "keys", "koko", "waco", "wars", "wheel")
    private val NOT_WORD = Regex("""[^\p{L}\p{N}]+""")
}
