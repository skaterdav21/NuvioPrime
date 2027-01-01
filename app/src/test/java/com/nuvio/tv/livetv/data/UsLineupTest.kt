package com.nuvio.tv.livetv.data

import com.nuvio.tv.livetv.model.LiveChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsLineupTest {
    private fun channel(name: String, group: String = "US ❖ ENTERTAINMENT") =
        LiveChannel("k:$name", "p", "P", name, null, null, null, "p/$group", group, 900, "http://x.invalid/1")

    private val la = "America/Los_Angeles"
    private val names = listOf(
        "US ★ 24/7 SEINFELD", "US ★ HBO EAST", "US ★ CNN HD", "US ★ ESPN 4K", "US ★ ESPN FHD", "US| ESPN HEVC RAW", "US ★ FOX NEWS", "US ★ E! HD", "US ★ A&E HD", "US ★ TNT FHD",
        "US ★ TBS", "US ★ HISTORY HD", "US ★ HISTORY WEST", "US ★ DISNEY CHANNEL", "US ★ USA NETWORK HD", "US ★ HGTV 4K", "US ★ FS1 HD", "US ★ NBA 07 PPV", "US ★ SPECTRUM SPORTSNET LA",
        "US ★ YES NETWORK", "US ★ ABC 7 NEW YORK (WABC)", "US ★ CBS 2 NEW YORK", "US ★ NBC 4 NEW YORK", "US ★ FOX 5 NEW YORK",
        "US ★ ABC 7 LOS ANGELES (KABC)", "US ★ CBS 2 LOS ANGELES (KCBS)", "US ★ NBC 4 LOS ANGELES", "US ★ KTTV FOX 11",
    ).map { channel(it) } + channel("UK ★ CNN HD", "UK ❖ NEWS") + channel("AR| HBO", "AR| MOVIES")
    private val index = UsLineup.index(names, home = "us")
    private fun page(guided: Set<String> = emptySet(), city: String = "", list: List<LiveChannel> = names) =
        UsLineup.page(list, UsLineup.View(index, guided), city, zone = la)

    @Test fun `one row for each channel, in a cable guide's order, without the fluff`() {
        assertEquals(
            listOf("ABC", "CBS", "NBC", "FOX", "SportsNet LA", "ESPN", "FS1", "CNN", "Fox News", "TNT", "TBS", "USA Network", "A&E", "E!", "HGTV", "History", "Disney Channel", "HBO"),
            page().channels.map { it.name },
        )
        assertEquals((1..18).toList(), page().channels.map { it.number })
    }

    @Test fun `a row plays the best feed, and every feed of it leads to that row`() {
        val espn = page().channels.first { it.name == "ESPN" }
        assertEquals("k:US ★ ESPN FHD", espn.key)
        assertEquals(espn.key, page().rowOf["k:US ★ ESPN 4K"])
        assertEquals("k:US ★ ESPN 4K", page(guided = setOf("k:US ★ ESPN 4K")).channels.first().key)
    }

    @Test fun `channels without listings go last, once there are listings`() {
        assertEquals(listOf("CNN", "HBO", "ABC"), page(guided = setOf("k:US ★ CNN HD", "k:US ★ HBO EAST")).channels.take(3).map { it.name })
    }

    @Test fun `the city follows the time zone until one is picked`() {
        assertEquals(listOf("los angeles", "new york"), index.cities)
        assertEquals("los angeles", index.city("", la))
        assertEquals("new york", index.city("", "Europe/Paris"))
        assertEquals("YES Network", page(city = "new york").channels[4].name)
    }

    @Test fun `no page for a playlist that isn't American`() {
        assertTrue(page(list = names.take(8)).channels.isEmpty())
        assertFalse(index.feeds.keys.any { it.startsWith("k:UK") || it.startsWith("k:AR") })
        assertTrue(UsLineup.index(listOf(channel("ESPN HD", "SPORTS")), home = "de").feeds.isEmpty())
    }
}
