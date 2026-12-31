package com.nuvio.tv.core.prime

import android.content.SharedPreferences
import android.util.Base64
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.json.JSONArray
import org.json.JSONObject

/** Saved settings as text in a full backup, each with its type, so every one comes back exactly as it was. */
internal object FullBackupValues {
    fun encode(values: Map<String, Any?>): JSONObject = JSONObject().also { out ->
        for ((key, value) in values) {
            val (type, saved) = when (value) {
                is Boolean -> "b" to value
                is Int -> "i" to value
                is Long -> "l" to value.toString() // As text: JSON numbers can't keep every one of these exactly.
                is Float -> "f" to value.toString()
                is Double -> "d" to value.toString()
                is String -> "s" to value
                is Set<*> -> "a" to JSONArray(value.filterIsInstance<String>().sorted())
                is ByteArray -> "x" to Base64.encodeToString(value, Base64.NO_WRAP)
                else -> continue
            }
            out.put(key, JSONObject().put("t", type).put("v", saved))
        }
    }

    /** Throws on anything it doesn't know, so a restore stops before it has changed anything. */
    fun decode(saved: JSONObject): Map<String, Any> = saved.keys().asSequence().associateWith { key ->
        val entry = saved.getJSONObject(key)
        when (val type = entry.getString("t")) {
            "b" -> entry.getBoolean("v")
            "i" -> entry.getInt("v")
            "l" -> entry.getString("v").toLong()
            "f" -> entry.getString("v").toFloat()
            "d" -> entry.getString("v").toDouble()
            "s" -> entry.getString("v")
            "a" -> entry.getJSONArray("v").let { list -> (0 until list.length()).mapTo(LinkedHashSet()) { list.getString(it) } }
            "x" -> Base64.decode(entry.getString("v"), Base64.NO_WRAP)
            else -> error("Unknown setting type $type")
        }
    }

    fun write(into: MutablePreferences, values: Map<String, Any>) = values.forEach { (key, value) ->
        when (value) {
            is Boolean -> into[booleanPreferencesKey(key)] = value
            is Int -> into[intPreferencesKey(key)] = value
            is Long -> into[longPreferencesKey(key)] = value
            is Float -> into[floatPreferencesKey(key)] = value
            is Double -> into[doublePreferencesKey(key)] = value
            is String -> into[stringPreferencesKey(key)] = value
            is ByteArray -> into[byteArrayPreferencesKey(key)] = value
            is Set<*> -> into[stringSetPreferencesKey(key)] = value.filterIsInstance<String>().toSet()
        }
    }

    /** Replaces everything in [prefs]. */
    fun replace(prefs: SharedPreferences, values: Map<String, Any>) {
        val edit = prefs.edit().clear()
        values.forEach { (key, value) ->
            when (value) {
                is Boolean -> edit.putBoolean(key, value)
                is Int -> edit.putInt(key, value)
                is Long -> edit.putLong(key, value)
                is Float -> edit.putFloat(key, value)
                is String -> edit.putString(key, value)
                is Set<*> -> edit.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
        check(edit.commit()) { "A restored setting could not be saved" }
    }
}
