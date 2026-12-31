// theme-check: off: the table of each theme's own colours
package com.nuvio.tv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Nuvio Prime's own themes: the looks of two other Nuvio apps, written as values like the rest (docs/THEMES.md). */
internal object PrimeSkins {
    private fun fixed(argb: Long) = SkinTone.Fixed(Color(argb))

    /** After Notflix Launcher (NotflixAccent, NotflixVisualSpec): flat near-black panels, 4 dp corners, a white outline. */
    val NOTFLIX = run {
        val surface = fixed(0xFF18181D)
        val raised = fixed(0xFF24242D)
        val line = fixed(0xFF26262C)
        val white = fixed(0xFFF4F4F5)
        val highlight = SkinTone.Mix(surface, SkinTone.Accent, 0.22f)
        SkinSpec(
            palette = SkinPaletteSpec(
                ring = white, highlight = highlight, background = fixed(0xFF0B0B0D), panel = surface, card = surface, raised = raised,
                field = fixed(0xFF202028), playerOverlay = fixed(0xD90B0B0D)
            ),
            border = line,
            textSecondary = fixed(0xFFC4C4CC),
            textTertiary = fixed(0xFF93939F),
            inset = fixed(0xFF101014),
            panel = SkinPanelSpec(fill = SkinPaint(surface), rim = SkinPaint(line)),
            drawerCorner = 8.dp,
            navFocus = SkinNavSpec(fill = white, content = fixed(0xFF0B0B0D)),
            navSelected = SkinNavSpec(fill = raised, content = white),
            overlayButton = fixed(0xB318181D),
            controlFocusRing = white,
            pages = SkinPagesSpec(card = surface, raised = raised, focus = highlight, line = line, track = fixed(0xFF3A3A42)),
            parts = SkinParts(
                controlCorner = 4.dp, rowCorner = 4.dp, fieldCorner = 4.dp, overlayCorner = 4.dp, badgeCorner = 2.dp, dialogCorner = 8.dp,
                tileRing = 3.dp, buttonLift = 1.04f
            )
        )
    }

    /** After Nuvio Legacy (iqui27/nuvio-native-legacy): pages almost black, a dark frosted island for menus, white highlights. */
    val LEGACY = run {
        val card = fixed(0xFF131417)
        val raised = fixed(0xFF1E2025)
        val line = fixed(0x1FFFFFFF)
        val white = fixed(0xFFF5F6F8)
        val highlight = SkinTone.Mix(fixed(0xFF2A2C33), SkinTone.Accent, 0.16f)
        SkinSpec(
            palette = SkinPaletteSpec(
                ring = white, highlight = highlight, background = fixed(0xFF060608), panel = fixed(0xF0121316), card = card, raised = raised,
                field = fixed(0xFF0C0D10), playerOverlay = fixed(0xCC060608)
            ),
            border = line,
            textSecondary = fixed(0xFFBCBFC7),
            textTertiary = fixed(0xFF8E919A),
            inset = fixed(0xFF18191D),
            softRows = true,
            panel = SkinPanelSpec(
                fill = SkinPaint(fixed(0xF0121316)), fillOverFrost = SkinPaint(fixed(0xB8121316)), fillResting = SkinPaint(fixed(0xE0121316)),
                fillInPage = SkinPaint(fixed(0xFF0C0D10)), rim = SkinPaint(line), frost = true
            ),
            drawerScrim = 0.4f,
            drawerCorner = 28.dp,
            navFocus = SkinNavSpec(fill = white, content = fixed(0xFF101114)),
            navSelected = SkinNavSpec(fill = fixed(0x2EFFFFFF), content = white),
            sideMenuPill = true,
            navIcon = fixed(0xE6FFFFFF),
            overlayButton = fixed(0xB3121316),
            controlFocusRing = white,
            pages = SkinPagesSpec(card = card, raised = raised, focus = highlight, line = line, track = fixed(0xFF3A3D45)),
            parts = SkinParts(rowCorner = 12.dp, fieldCorner = 12.dp, dialogCorner = 28.dp)
        )
    }

    /** After Eclipse TV (PrimitiveTokens, EclipseColors): blue-black glass, a teal light on whatever is highlighted. */
    val ECLIPSE = run {
        val panel = fixed(0xF1091016)
        val card = fixed(0xFF101B24)
        val raised = fixed(0xFF192937)
        val line = fixed(0xFF293C4B)
        val highlight = SkinTone.Mix(raised, SkinTone.Accent, 0.24f)
        val ink = fixed(0xFF04110F)
        SkinSpec(
            palette = SkinPaletteSpec(
                ring = SkinTone.Accent, highlight = highlight, background = fixed(0xFF020203), panel = panel, card = card, raised = raised,
                field = fixed(0xFF111C26), playerOverlay = fixed(0xD9091016)
            ),
            border = line,
            textSecondary = fixed(0xFFC2CECE),
            textTertiary = fixed(0xFF9AA9AB),
            inset = fixed(0xFF0B141B),
            softRows = true,
            panel = SkinPanelSpec(
                fill = SkinPaint(panel), fillOverFrost = SkinPaint(fixed(0xC4091016)), fillResting = SkinPaint(fixed(0xE0091016)),
                fillInPage = SkinPaint(fixed(0xFF0B141B)), rim = SkinPaint(line), frost = true
            ),
            drawerCorner = 20.dp,
            navFocus = SkinNavSpec(fill = SkinTone.Accent, content = ink),
            navSelected = SkinNavSpec(fill = highlight, content = SkinTone.Accent),
            overlayButton = fixed(0xB3091016),
            controlFocusRing = SkinTone.Accent,
            pages = SkinPagesSpec(card = card, raised = raised, focus = highlight, line = line, track = fixed(0xFF293C4B)),
            parts = SkinParts(rowCorner = 14.dp, fieldCorner = 14.dp, dialogCorner = 24.dp)
        )
    }

    /** After NuvioTV Cinema (inspired by a TV streaming box's own app): soft charcoal pages, big round corners, white highlights that lift. */
    val CINEMA = run {
        val card = fixed(0xFF333336)
        val raised = fixed(0xFF48484B)
        val line = fixed(0x26FFFFFF)
        val white = fixed(0xFFFFFFFF)
        val highlight = fixed(0xFF636366)
        SkinSpec(
            palette = SkinPaletteSpec(
                ring = white, highlight = highlight, background = fixed(0xFF1E1E20), panel = fixed(0xF02C2C2E), card = card, raised = raised,
                field = fixed(0xFF2A2A2C), playerOverlay = fixed(0xCC1C1C1E)
            ),
            border = line,
            textSecondary = fixed(0xFFD1D1D6),
            textTertiary = fixed(0xFFAEAEB2),
            inset = fixed(0xFF28282A),
            softRows = true,
            panel = SkinPanelSpec(
                fill = SkinPaint(fixed(0xF02C2C2E)), fillOverFrost = SkinPaint(fixed(0xB02C2C2E)), fillResting = SkinPaint(fixed(0xD93A3A3C)),
                fillInPage = SkinPaint(fixed(0xFF28282A)), rim = SkinPaint(line), frost = true
            ),
            drawerScrim = 0.35f,
            drawerCorner = 32.dp,
            navFocus = SkinNavSpec(fill = white, content = fixed(0xFF1C1C1E)),
            navSelected = SkinNavSpec(fill = fixed(0x33FFFFFF), content = white),
            sideMenuPill = true,
            navIcon = white,
            overlayButton = fixed(0xB33A3A3C),
            controlFocusRing = white,
            pages = SkinPagesSpec(card = card, raised = raised, focus = highlight, line = line, track = fixed(0xFF545458)),
            parts = SkinParts(rowCorner = 18.dp, fieldCorner = 18.dp, dialogCorner = 32.dp)
        )
    }
}
