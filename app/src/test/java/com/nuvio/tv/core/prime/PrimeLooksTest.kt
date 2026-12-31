package com.nuvio.tv.core.prime

import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.data.local.LayoutPreferenceDataStore
import com.nuvio.tv.data.local.ProfileDataStoreFactory
import com.nuvio.tv.data.local.ThemeDataStore
import com.nuvio.tv.domain.model.AppSkin
import com.nuvio.tv.domain.model.AppTheme
import com.nuvio.tv.domain.model.HomeLayout
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Goes through the real stores, so a look that names a setting wrongly fails here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PrimeLooksTest {
    private val factory = ProfileDataStoreFactory(RuntimeEnvironment.getApplication())
    private val profiles = mockk<ProfileManager>(relaxed = true) { every { activeProfileId } returns MutableStateFlow(1) }
    private val theme = ThemeDataStore(factory, profiles)
    private val layout = LayoutPreferenceDataStore(factory, profiles)

    @Test fun `each look sets its theme and Home, and Prime's own comes back`() = runBlocking {
        theme.setLook(PrimeLook.NOTFLIX)
        assertEquals(PrimeLook.NOTFLIX, theme.look.first())
        assertEquals(AppSkin.NOTFLIX to AppSkin.NOTFLIX, theme.skins.first())
        assertEquals(AppTheme.CUSTOM, theme.themeSelection.first().theme)
        assertEquals(0xE50914, theme.themeSelection.first().customColors.first)
        assertEquals(4, layout.posterCardCornerRadiusDp.first())
        assertEquals(140, layout.posterCardWidthDp.first())
        assertEquals(210, layout.posterCardHeightDp.first())
        assertTrue(layout.focusedPosterBackdropTrailerEnabled.first())
        assertEquals(1, layout.focusedPosterBackdropExpandDelaySeconds.first())
        assertTrue(layout.sidebarCollapsedByDefault.first())
        assertTrue(layout.topMenuEnabled.first() && layout.modernSidebarEnabled.first())
        assertTrue(layout.modernLandscapePostersEnabled.first())

        theme.setLook(PrimeLook.LEGACY)
        assertEquals(AppSkin.LEGACY to AppSkin.LEGACY, theme.skins.first())
        assertTrue(layout.modernSidebarEnabled.first())
        assertTrue(layout.modernHeroFullScreenBackdropEnabled.first())
        assertFalse(layout.focusedPosterBackdropTrailerEnabled.first())
        assertFalse(layout.topMenuEnabled.first())

        theme.setLook(PrimeLook.ECLIPSE)
        assertEquals(AppSkin.ECLIPSE to AppSkin.ECLIPSE, theme.skins.first())
        assertTrue(layout.topMenuEnabled.first())

        theme.setLook(PrimeLook.NUVIO_ONE)
        assertEquals(AppSkin.CLASSIC to AppSkin.CLASSIC, theme.skins.first())
        assertFalse(layout.modernHeroLandingEnabled.first())
        assertFalse(layout.modernSidebarEnabled.first())

        theme.setLook(PrimeLook.PRIME)
        assertTrue(layout.modernHeroLandingEnabled.first())
        assertEquals(126, layout.posterCardWidthDp.first())
    }

    @Test fun `changes made to a look come back with it, and other settings are left alone`() = runBlocking {
        theme.setLook(PrimeLook.PRIME)
        layout.setPosterCardCornerRadiusDp(8)
        layout.setHideUnreleasedContent(true)
        theme.setLook(PrimeLook.LEGACY)
        theme.setTheme(AppTheme.OCEAN)
        theme.setLook(PrimeLook.PRIME)
        assertEquals(8, layout.posterCardCornerRadiusDp.first())
        theme.setLook(PrimeLook.LEGACY)
        assertEquals(AppTheme.OCEAN, theme.themeSelection.first().theme)
        assertTrue(layout.hideUnreleasedContent.first())
        assertEquals(HomeLayout.MODERN, layout.selectedLayout.first())
    }

    @Test fun `a look only sets settings that go back when it is left`() = PrimeLook.entries.forEach { look ->
        val (themeValues, layoutValues) = PrimeLooks.values(look)
        assertTrue("$look", PrimeLooks.THEME_KEYS.containsAll(themeValues.keys))
        assertTrue("$look", PrimeLooks.LAYOUT_KEYS.containsAll(layoutValues.keys))
    }
}
