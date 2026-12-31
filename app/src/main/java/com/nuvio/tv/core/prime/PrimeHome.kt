package com.nuvio.tv.core.prime

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Home's clean-up and poster badges (Settings > Layout), from Nuvio TV Enhanced (Hossam-Ali). In its own preferences
 * file, which Setup Sync and Nuvio Remote also write; the cards read the choices as Compose state, which costs nothing.
 */
object PrimeHome {
    const val STORE = "prime_home"
    private const val HIDE_DUPLICATES = "hide_duplicate_titles"
    private const val RATINGS = "ratings_on_posters"
    private const val NEW_EPISODES = "new_episode_badges"

    private lateinit var prefs: SharedPreferences
    // Held here: the preferences keep only a weak reference to it.
    private val changes = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> read() }

    private val _hideDuplicates = MutableStateFlow(false)
    val hideDuplicates: StateFlow<Boolean> = _hideDuplicates.asStateFlow()
    var ratings by mutableStateOf(false)
        private set
    var newEpisodes by mutableStateOf(true)
        private set

    /** The shows in Continue Watching whose next episode has just come out, by id. */
    var fresh by mutableStateOf<Set<String>>(emptySet())

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        read()
        prefs.registerOnSharedPreferenceChangeListener(changes)
    }

    private fun read() {
        _hideDuplicates.value = prefs.getBoolean(HIDE_DUPLICATES, false)
        ratings = prefs.getBoolean(RATINGS, false)
        newEpisodes = prefs.getBoolean(NEW_EPISODES, true)
    }

    fun setHideDuplicates(on: Boolean) = write(HIDE_DUPLICATES, on)
    fun showRatings(on: Boolean) = write(RATINGS, on)
    fun showNewEpisodes(on: Boolean) = write(NEW_EPISODES, on)

    private fun write(key: String, on: Boolean) {
        prefs.edit().putBoolean(key, on).apply()
        read()
    }
}
