package com.nuvio.tv.core.prime

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.core.profile.ProtectedProfilePreferences
import com.nuvio.tv.data.local.ProfileDataStoreFactory
import com.nuvio.tv.data.local.profileDataStore
import com.nuvio.tv.data.simkl.AndroidSimklAuthStorage
import com.nuvio.tv.music.MusicSecurePreferencesStore
import com.nuvio.tv.youtube.YouTubeAccountScopes
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * The part of a full backup that the ordinary backup file (LiveTvBackupFile) leaves out: every sign-in and key, and
 * the settings the Nuvio account keeps. Sign-ins are locked with this TV's own keys on disk, so they are opened here,
 * travel inside the PIN-locked file, and are locked again with the other TV's keys.
 *
 * Left out on purpose: the Nuvio sign-in itself (two devices on one session sign each other out), watch history and
 * library (they come back with that sign-in), caches, and downloads.
 */
@Singleton
class FullBackupStores @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val factory: ProfileDataStoreFactory,
    private val profiles: ProfileManager,
    private val simkl: AndroidSimklAuthStorage
) {
    suspend fun collect(): JSONArray {
        val out = JSONArray()
        fun add(kind: String, name: String, profile: Int, values: Map<String, Any?>) {
            if (values.isNotEmpty()) out.put(JSONObject().put("kind", kind).put("name", name).put("profile", profile).put("values", FullBackupValues.encode(values)))
        }
        suspend fun DataStore<Preferences>.values() = data.first().asMap().entries.associate { (key, value) -> key.name to value }
        val ids = profiles.profiles.value.map { it.id }.ifEmpty { listOf(1) }

        add(PROFILES, PROFILES, 0, context.profileDataStore.values() - ACTIVE_PROFILE)
        for (feature in FEATURES) {
            for (id in ids) if (dataStoreExists(if (id == 1) feature else "${feature}_p$id")) add(FEATURE, feature, id, factory.getRaw(id, feature).values())
            if (dataStoreExists("${feature}_shared")) add(FEATURE, feature, 0, factory.getShared(feature).values())
        }
        for (name in PLAIN) if (prefsExist(name)) add(PREFS, name, 0, prefs(name).all)
        for ((name, alias) in LOCKED) {
            val store = ProtectedProfilePreferences(context, name, alias)
            for (id in store.profileIds()) store.read(id)?.let { add(LOCK, name, id, mapOf(TEXT to it)) }
        }
        for (name in MUSIC) for (id in ids) {
            if (prefsExist("${name}_p$id")) add(MUSIC_KEYS, name, id, MusicSecurePreferencesStore.create(context, "${name}_p$id").all)
        }
        for (id in ids) add(SIMKL, SIMKL, id, simkl.exportForBackup(id))
        add(YOUTUBE, YOUTUBE, 0, YouTubeAccountScopes.exportForBackup(context))
        return out
    }

    /** One saved store, read and checked. */
    class Entry(val kind: String, val name: String, val profile: Int, val values: Map<String, Any>)

    /** Reads [saved] without changing anything; stores this version doesn't know are left out. Throws when it can't be read. */
    fun parse(saved: JSONArray): List<Entry> = (0 until saved.length()).map { i ->
        val e = saved.getJSONObject(i)
        Entry(e.getString("kind"), e.getString("name"), e.getInt("profile"), FullBackupValues.decode(e.getJSONObject("values")))
    }.filter { e ->
        e.profile in 0..ProfileManager.MAX_PROFILES && when (e.kind) {
            FEATURE -> e.name in FEATURES
            PREFS -> e.name in PLAIN
            LOCK -> e.name in LOCKED && e.profile > 0
            MUSIC_KEYS -> e.name in MUSIC && e.profile > 0
            SIMKL -> e.profile > 0
            else -> e.kind == PROFILES || e.kind == YOUTUBE
        }
    }

    /** Puts [entries] back, each store exactly as it was saved. The app has to start again afterwards. */
    suspend fun apply(entries: List<Entry>) {
        for (e in entries) when (e.kind) {
            PROFILES -> context.profileDataStore.edit { FullBackupValues.write(it, e.values - ACTIVE_PROFILE) }
            FEATURE -> (if (e.profile == 0) factory.getShared(e.name) else factory.getRaw(e.profile, e.name)).edit {
                it.clear()
                FullBackupValues.write(it, e.values)
            }
            PREFS -> FullBackupValues.replace(prefs(e.name), e.values)
            LOCK -> ProtectedProfilePreferences(context, e.name, LOCKED.getValue(e.name)).write(e.profile, e.values[TEXT] as? String)
            MUSIC_KEYS -> FullBackupValues.replace(MusicSecurePreferencesStore.create(context, "${e.name}_p${e.profile}"), e.values)
            SIMKL -> simkl.restoreFromBackup(e.profile, e.values)
            YOUTUBE -> YouTubeAccountScopes.restoreFromBackup(context, e.values.mapValues { it.value.toString() })
        }
    }

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    private fun prefsExist(name: String) = File(context.applicationInfo.dataDir, "shared_prefs/$name.xml").exists()
    private fun dataStoreExists(name: String) = File(context.filesDir, "datastore/$name.preferences_pb").let { it.exists() && it.length() > 0 }

    internal companion object {
        private const val PROFILES = "profiles"
        private const val FEATURE = "feature"
        private const val PREFS = "prefs"
        private const val LOCK = "locked"
        private const val MUSIC_KEYS = "music"
        private const val SIMKL = "simkl"
        private const val YOUTUBE = "youtube"
        private const val TEXT = "text"
        /** Which profile is open is each TV's own. */
        private const val ACTIVE_PROFILE = "active_profile_id"

        /** The settings kept per Nuvio profile (ProfileDataStoreFactory). */
        val FEATURES = setOf(
            "addon_preferences", "ambient_mode_settings", "animeskip_settings", "audio_delay_route_preference", "collections",
            "debrid_settings", "discover", "discover_ask", "discover_mixes", "episode_orders", "experience_settings",
            "layout_settings", "mdblist_settings", "mix_continue_watching", "player_settings", "plugin_settings",
            "search_history", "stream_badge_settings", "theme_settings", "tmdb_settings", "track_preference",
            "trailer_settings", "trakt_auth_store", "trakt_settings"
        )

        /** Plain settings files the ordinary backup leaves out: they hold sign-ins, or small choices nothing else carries. */
        val PLAIN = setOf(
            "simkl_auth_v2", "launcher_cameras", "local_playback_webhook", "seekr", "mui_live_tv", "mui_on_demand",
            "calendar_home", "nutube_bell", "nutube_quality", "nuvio_seven_band_equalizer", "nuvio_tv_autosync", "nuvio_audio_sync_settings"
        )

        /** Files locked with this TV's keystore, and the name of each one's key. */
        val LOCKED = mapOf(
            "media_servers" to "com.nuvio.tv.mediaservers.v1",
            "mdblist_auth" to "com.nuvio.tv.mdblist.credentials.v1",
            "discover_ask_keys" to "discover_ask_keys_v1"
        )

        /** Music's locked files, one per profile. Not its queue: that is what was playing here. */
        val MUSIC = setOf(
            "nuvio_music_library", "nuvio_music_addons_secure", "nuvio_music_lastfm_secure", "nuvio_music_listenbrainz_secure",
            "nuvio_music_webdav", "nuvio_music_navidrome", "nuvio_music_drive", "nuvio_music_emby", "music_spotify_web_secure"
        )
    }
}
