package com.nuvio.tv.livetv.data

import com.nuvio.tv.livetv.model.EpgSource
import com.nuvio.tv.livetv.model.LiveChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Provider names against the names real public guides use (EPGTalk's US, US locals and UK guides, December 2026). */
class GuideLooseNamesTest {
    private fun same(provider: String, guide: String) =
        GuideLooseNames.keys(provider).any { it in GuideLooseNames.keys(guide) }

    private fun channel(name: String, group: String = "") =
        LiveChannel(name, "p", "Playlist", name, null, null, null, group, group, 1, "http://127.0.0.1/$name")

    @Test fun `provider names find the public guide's channel`() {
        listOf(
            "US| COMEDY CENTRAL ᴿᴬᵂ" to "Comedy Central East HD", "US| CNN HD" to "Cable News Network", "US| OWN" to "Oprah Winfrey Network HD",
            "USA | FOX SPORTS 1 FHD" to "FS1 HD", "US: USA NETWORK" to "USA Network East HD", "US| SHOWTIME 2" to "SHO 2 HD",
            "US| HGTV 4K" to "Home & Garden Television HD", "US| NICK JR" to "Nick Jr HD", "US| HBO WEST" to "HBO (Pacific)",
            "UK| BBC ONE FHD" to "UK - BBC ONE", "UK| DAVE" to "U&Dave HD", "UK| ITV 2 +1" to "ITV2 +1", "UK| CHANNEL 4" to "Channel 4 HD",
            "US| ABC 7 LOS ANGELES KABC" to "US - ABC Los Angeles", "US| FOX 5 ATLANTA" to "5.1 FOX Atlanta", "US| NBC 4 NEW YORK" to "NBC New York",
            "US| CBS 2 (KCBS)" to "CBS KCBS Los Angeles"
        ).forEach { (provider, guide) -> assertTrue("$provider / $guide: ${GuideLooseNames.keys(provider)} ${GuideLooseNames.keys(guide)}", same(provider, guide)) }
    }

    @Test fun `Strong 8K's own way of naming channels is read`() {
        listOf(
            "US ★ ESPN 2 FHD" to "ESPN2 HD", "VIP ★ ESPN 4K" to "ESPN", "PRIME| BBC EARTH ᴿᴬᵂ" to "BBC Earth", "US ★ FOX 6 BIRMINGHAM HD" to "FOX [Birmingham]",
            "US ★ CNN HD" to "US - CNN", "UK ★ SKY SPORTS F1" to "skysportsf1"
        ).forEach { (provider, guide) -> assertTrue("$provider / $guide: ${GuideLooseNames.keys(provider)} ${GuideLooseNames.keys(guide)}", same(provider, guide)) }
        assertFalse(same("US ★ FOX 6 BIRMINGHAM HD", "FOX [Dothan AL]"))
    }

    @Test fun `EPGenius's borrowed names and filler channels are not matched`() {
        val url = GuideHelpers.ALL.first { it.name == "EPGenius" }.url
        assertEquals(listOf("US - ACC NETWORK", "ACCNetwork"), GuideHelpers.ownNames(url, "ACCNetwork.us", listOf("US - ACC NETWORK", "Acc Network", "Usa Network")))
        assertNull(GuideHelpers.ownNames(url, "dummy-1714143", listOf("Amc", "Amc")))
        val codes = setOf("us", "uk", "ca")
        assertEquals(setOf("uk"), GuideHelpers.entryCodes("skysports1.uk", listOf("Sky Sports 1"), codes))
        assertEquals(setOf("us"), GuideHelpers.entryCodes("PittsburghPenguins.nhl", listOf("NHL - PITTSBURGH PENGUINS"), codes))
        assertEquals(setOf("us"), GuideHelpers.entryCodes("400000103", listOf("The Conners"), codes))
        assertEquals(emptySet<String>(), GuideHelpers.entryCodes("SportKlub4.hr", listOf("HR: SPORT KLUB 4"), codes))
    }

    @Test fun `different channels stay apart`() {
        listOf(
            "US| COMEDY CENTRAL WEST" to "Comedy Central East HD", "UK| ITV 2" to "ITV2 +1", "US| ESPN" to "ESPN2 HD", "US| ESPN 2" to "ESPN HD",
            "US| FOX NEWS" to "FOX New York", "US| NBC SPORTS" to "NBC New York", "US| FOX 5 ATLANTA" to "FOX New York", "US| ABC NEW YORK" to "CBS New York",
            "US| MTV" to "MTV2", "US| MTV" to "MTV Live", "US| WEATHER CHANNEL" to "The Weather Network", "UK| CHANNEL 4" to "Channel 5"
        ).forEach { (a, b) -> assertFalse("$a / $b", same(a, b)) }
    }

    @Test fun `nothing left of a name matches nothing`() {
        assertTrue(GuideLooseNames.keys("US| 4K HD").isEmpty())
        assertTrue(GuideLooseNames.keys("").isEmpty())
    }

    @Test fun `a public guide only reaches its own countries`() {
        val us = channel("US| DISCOVERY CHANNEL")
        val uk = channel("UK| DISCOVERY CHANNEL")
        val grouped = channel("DISCOVERY CHANNEL", "UK | DOCUMENTARY")
        val plain = channel("Discovery Channel")
        val index = GuideLooseIndex(listOf(us, uk, grouped, plain), home = "us")
        assertEquals(listOf(us, plain), index.find(listOf("Discovery Channel HD"), setOf("us")))
        assertEquals(listOf(uk, grouped), index.only(listOf(us, uk, grouped, plain), setOf("uk")).toList())
        assertEquals(listOf(us), GuideLooseIndex(listOf(us, plain), home = null).find(listOf("Discovery"), setOf("us")))
    }

    @Test fun `public guide links are recognized however they were added`() {
        assertEquals(setOf("us"), GuideHelpers.codesOf("http://raw.githubusercontent.com/acidjesuz/EPGTalk/master/US_guide.xml.gz"))
        assertEquals(setOf("us"), GuideHelpers.codesOf("https://epgshare01.online/epgshare01/epg_ripper_US_LOCALS1.xml.gz"))
        assertEquals(setOf("de"), GuideHelpers.codesOf("https://epgshare01.online/epgshare01/epg_ripper_DE1.xml.gz"))
        assertNull(GuideHelpers.codesOf("https://epgshare01.online/epgshare01/epg_ripper_ALL_SOURCES1.xml.gz"))
        assertNull(GuideHelpers.codesOf("http://provider.example/xmltv.php?username=a&password=b"))
    }

    @Test fun `switching countries only touches their public guides`() {
        val own = EpgSource("own", "Mine", "http://provider.example/xmltv.php")
        val (add, none) = GuideHelpers.changes(setOf("us"), listOf(own))
        assertEquals(GuideHelpers.forCode("us"), add)
        assertTrue(none.isEmpty())
        val withUs = listOf(own) + add.mapIndexed { i, h -> EpgSource("h$i", h.name, h.url) }
        assertTrue(GuideHelpers.isOn("us", withUs))
        val (addUk, removeUs) = GuideHelpers.changes(setOf("uk"), withUs)
        assertEquals(GuideHelpers.forCode("uk") - GuideHelpers.forCode("us").toSet(), addUk)
        // EPGenius covers both countries, so it stays.
        assertEquals(withUs.drop(2), removeUs)
        assertEquals(emptyList<GuideHelpers.Helper>() to emptyList<EpgSource>(), GuideHelpers.changes(setOf("us"), withUs))
    }

    @Test fun `countries list counts channels without a guide`() {
        val list = listOf(channel("US| A"), channel("US| B"), channel("UK| C"), channel("XX| D"), channel("E"))
        val got = GuideHelpers.countries(list, { it.name == "US| A" }, emptyList(), home = null)
        assertEquals(listOf(GuideHelpers.Country("uk", 1, 1, false), GuideHelpers.Country("us", 2, 1, false)).toSet(), got.toSet())
    }

    @Test fun `a guide that only says a channel has signed off has no real listing`() {
        assertTrue(LiveTvRepository.isPlaceholderTitle("SIGN OFF"))
        assertTrue(!LiveTvRepository.isPlaceholderTitle("Sign Off: A Farewell"))
    }
}
