package com.nuvio.tv.core.prime

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import com.nuvio.tv.domain.model.AppFont
import com.nuvio.tv.domain.model.AppSkin
import com.nuvio.tv.domain.model.AppTheme
import com.nuvio.tv.domain.model.CustomThemeColors
import com.nuvio.tv.domain.model.HomeLayout
import org.json.JSONObject

/** A look for the whole app after one of the forks: its theme, colour, menu, Home and posters together. */
enum class PrimeLook {
    PRIME, NOTFLIX, NUVIO_ONE, LEGACY, ECLIPSE, CINEMA;

    companion object {
        fun of(name: String?): PrimeLook = entries.firstOrNull { it.name == name } ?: PRIME
    }
}

/**
 * What each [PrimeLook] sets. They are ordinary settings (ThemeDataStore's and LayoutPreferenceDataStore's, by their
 * saved names), so any of them can still be changed afterwards. One a look leaves out goes back to the app's own default.
 */
internal object PrimeLooks {
    const val LAYOUT_FEATURE = "layout_settings"

    val THEME_KEYS = setOf("selected_theme", "custom_theme_colors", "selected_font", "amoled_mode", "amoled_surfaces_mode", "launcher_skin", "settings_skin")
    val LAYOUT_KEYS = setOf(
        "selected_layout", "modern_sidebar_enabled", "top_menu_enabled", "catalog_type_suffix_enabled", "always_show_landscape_clearlogo", "glass_sidepanel_enabled", "sidebar_collapsed_by_default", "hero_section_enabled",
        "modern_hero_landing", "modern_hero_full_screen_backdrop", "modern_landscape_posters_enabled", "modern_poster_labels_enabled",
        "poster_card_width_dp", "poster_card_height_dp", "poster_card_corner_radius_dp", "focused_poster_backdrop_expand_enabled",
        "focused_poster_backdrop_expand_delay_seconds", "focused_poster_backdrop_trailer_enabled"
    )

    private fun theme(skin: AppSkin, accent: AppTheme) = mapOf<String, Any>(
        "launcher_skin" to skin.name, "settings_skin" to skin.name, "selected_theme" to accent.name, "selected_font" to AppFont.INTER.name
    )

    /** [look]'s theme and layout settings as it comes. */
    fun values(look: PrimeLook): Pair<Map<String, Any>, Map<String, Any>> = when (look) {
        PrimeLook.PRIME -> emptyMap<String, Any>() to emptyMap()
        PrimeLook.NOTFLIX -> theme(AppSkin.NOTFLIX, AppTheme.CUSTOM) + ("custom_theme_colors" to CustomThemeColors.solid(0xE50914).encode()) to mapOf(
            "selected_layout" to HomeLayout.MODERN.name, "modern_sidebar_enabled" to true, "top_menu_enabled" to true, "sidebar_collapsed_by_default" to true,
            "modern_hero_landing" to true, "modern_landscape_posters_enabled" to true, "always_show_landscape_clearlogo" to true, "catalog_type_suffix_enabled" to false,
            "poster_card_width_dp" to 140, "poster_card_height_dp" to 210, "poster_card_corner_radius_dp" to 4,
            "focused_poster_backdrop_expand_enabled" to true, "focused_poster_backdrop_expand_delay_seconds" to 1,
            "focused_poster_backdrop_trailer_enabled" to true
        )
        PrimeLook.NUVIO_ONE -> theme(AppSkin.CLASSIC, AppTheme.WHITE) to mapOf(
            "selected_layout" to HomeLayout.MODERN.name, "modern_hero_landing" to false
        )
        PrimeLook.LEGACY -> theme(AppSkin.LEGACY, AppTheme.WHITE) to mapOf(
            "selected_layout" to HomeLayout.MODERN.name, "modern_sidebar_enabled" to true, "modern_hero_landing" to false,
            "modern_hero_full_screen_backdrop" to true, "poster_card_corner_radius_dp" to 12
        )
        PrimeLook.ECLIPSE -> theme(AppSkin.ECLIPSE, AppTheme.CUSTOM) + ("custom_theme_colors" to CustomThemeColors.solid(0x5CE6CF).encode()) to mapOf(
            "selected_layout" to HomeLayout.MODERN.name, "modern_sidebar_enabled" to true, "top_menu_enabled" to true, "sidebar_collapsed_by_default" to true,
            "modern_hero_landing" to false, "modern_hero_full_screen_backdrop" to true, "modern_landscape_posters_enabled" to true,
            "always_show_landscape_clearlogo" to true, "poster_card_corner_radius_dp" to 12
        )
        PrimeLook.CINEMA -> theme(AppSkin.CINEMA, AppTheme.WHITE) to mapOf(
            "selected_layout" to HomeLayout.MODERN.name, "modern_sidebar_enabled" to true, "modern_hero_landing" to true,
            "poster_card_width_dp" to 140, "poster_card_height_dp" to 210, "poster_card_corner_radius_dp" to 16,
            "focused_poster_backdrop_expand_enabled" to false, "catalog_type_suffix_enabled" to false
        )
    }

    fun pick(from: Preferences, keys: Set<String>): Map<String, Any> =
        from.asMap().entries.filter { it.key.name in keys }.associate { (key, value) -> key.name to value }

    /** [keys] become exactly [values]; the rest of [into] stays. */
    fun put(into: MutablePreferences, keys: Set<String>, values: Map<String, Any>) {
        into.asMap().keys.filter { it.name in keys }.forEach { into.remove(it) }
        FullBackupValues.write(into, values.filterKeys { it in keys })
    }

    /** [saved] with [look]'s settings as they are now. */
    fun remember(saved: String?, look: PrimeLook, theme: Map<String, Any>, layout: Map<String, Any>): String =
        read(saved).put(look.name, JSONObject().put("theme", FullBackupValues.encode(theme)).put("layout", FullBackupValues.encode(layout))).toString()

    /** [look]'s settings as they were when it was left; null when it hasn't been used, or can't be read. */
    fun recall(saved: String?, look: PrimeLook): Pair<Map<String, Any>, Map<String, Any>>? = runCatching {
        read(saved).optJSONObject(look.name)?.let { FullBackupValues.decode(it.getJSONObject("theme")) to FullBackupValues.decode(it.getJSONObject("layout")) }
    }.getOrNull()

    private fun read(saved: String?): JSONObject = saved?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
}
