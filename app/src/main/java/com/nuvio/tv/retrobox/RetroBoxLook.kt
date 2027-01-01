// theme-check: off (RetroBox's own palette: the test-card colour bars of a "Please Stand By" screen)
package com.nuvio.tv.retrobox

import androidx.compose.ui.graphics.Color

/** RetroBox's named colours: the SMPTE-style bars behind "Please Stand By". Everything else is NuvioTheme's. */
object RetroBoxLook {
    val StandByBars = listOf(
        Color(0xFFC0C0C0), Color(0xFFC0C000), Color(0xFF00C0C0), Color(0xFF00C000),
        Color(0xFFC000C0), Color(0xFFC00000), Color(0xFF0000C0)
    )
    /** The dim over a backdrop behind "Up Next", and the video behind the guide on the page. */
    val Scrim = Color(0xCC000000)
}
