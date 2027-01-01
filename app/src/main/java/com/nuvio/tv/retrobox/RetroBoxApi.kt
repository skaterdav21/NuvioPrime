package com.nuvio.tv.retrobox

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class RbProgram(
    val id: Long,
    val title: String,
    val label: String,
    val kind: String,
    val season: Int?,
    val episode: Int?,
    val year: String,
    val rating: String,
    val overview: String,
    val poster: String?,
    val backdrop: String?,
    val start: Double,
    val stop: Double,
    val contentEnd: Double,
    val status: String,
) {
    val episodeTag: String get() = if (season != null && episode != null) "S%02d E%02d".format(season, episode) else ""

    companion object {
        fun from(o: JSONObject?): RbProgram? {
            if (o == null) return null
            return RbProgram(
                id = o.optLong("id"),
                title = o.optString("title"),
                label = o.optString("label", o.optString("title")),
                kind = o.optString("kind"),
                season = if (o.has("season") && !o.isNull("season")) o.optInt("season") else null,
                episode = if (o.has("episode") && !o.isNull("episode")) o.optInt("episode") else null,
                year = o.optString("year"),
                rating = o.optString("rating"),
                overview = o.optString("overview"),
                poster = o.optString("poster_url").takeIf { it.startsWith("http") },
                backdrop = o.optString("backdrop_url").takeIf { it.startsWith("http") },
                start = o.optDouble("start"),
                stop = o.optDouble("stop"),
                contentEnd = o.optDouble("content_end"),
                status = o.optString("status"),
            )
        }
    }
}

data class RbChannel(
    val slug: String,
    val num: Int,
    val name: String,
    val group: String,
    val kind: String,
    val kids: Boolean,
    val now: RbProgram? = null,
    val next: RbProgram? = null,
    val programs: List<RbProgram> = emptyList(),
) {
    companion object {
        fun from(o: JSONObject): RbChannel {
            val progs = o.optJSONArray("programs")
            return RbChannel(
                slug = o.getString("slug"),
                num = o.optInt("num"),
                name = o.optString("name"),
                group = o.optString("group"),
                kind = o.optString("kind"),
                kids = o.optBoolean("kids"),
                now = RbProgram.from(o.optJSONObject("now")),
                next = RbProgram.from(o.optJSONObject("next")),
                programs = progs?.let { a -> (0 until a.length()).mapNotNull { RbProgram.from(a.optJSONObject(it)) } }
                    ?: emptyList(),
            )
        }
    }
}

/** What PlayBox says to play right now on a channel. */
data class RbTune(
    val mode: String,               // program | intermission | offair
    val program: RbProgram?,
    val next: RbProgram?,
    val url: String?,
    val offsetSec: Double,
    val resumeAt: Double,
    val serverNow: Double,
    val receivedAtMs: Long,
)

/** The server answered with an HTTP error ([code]: 404 is a link it doesn't know). */
class RetroBoxError(val code: Int) : Exception("HTTP $code")

/** PlayBox's RetroBox channels (skaterdav21/PlayBox). base is the user's private link, like https://playbox.tail1234.ts.net/u/AbC123 */
class RetroBoxApi(private val base: String) {

    private suspend fun get(path: String, method: String = "GET"): String = withContext(Dispatchers.IO) {
        val c = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 10_000
        c.readTimeout = 45_000
        c.setRequestProperty("User-Agent", "NuvioPrime-RetroBox")
        try {
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            if (code !in 200..299) throw RetroBoxError(code)
            body
        } finally {
            c.disconnect()
        }
    }

    suspend fun info(): JSONObject = JSONObject(get("/tv/api/info"))

    suspend fun lineup(): List<RbChannel> {
        val a = JSONObject(get("/tv/api/lineup")).getJSONArray("channels")
        return (0 until a.length()).map { RbChannel.from(a.getJSONObject(it)) }
    }

    suspend fun guide(hours: Int, start: Double): Pair<Double, List<RbChannel>> {
        val o = JSONObject(get("/tv/api/guide?hours=$hours&start=$start"))
        val a: JSONArray = o.getJSONArray("channels")
        return o.optDouble("now") to (0 until a.length()).map { RbChannel.from(a.getJSONObject(it)) }
    }

    suspend fun tune(slug: String): RbTune {
        val o = JSONObject(get("/tv/api/tune/$slug"))
        return RbTune(
            mode = o.optString("mode", "offair"),
            program = RbProgram.from(o.optJSONObject("program")),
            next = RbProgram.from(o.optJSONObject("next")),
            url = o.optString("url").takeIf { it.startsWith("http") },
            offsetSec = o.optDouble("offset", 0.0).let { if (it.isNaN()) 0.0 else it },
            resumeAt = o.optDouble("resume_at", 0.0).let { if (it.isNaN()) 0.0 else it },
            serverNow = o.optDouble("now"),
            receivedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun heartbeat(slug: String) {
        runCatching { get("/tv/api/heartbeat/$slug", "POST") }
    }

    companion object {
        /** Accepts the /me page link, the RetroBox link, or an M3U link and returns https://host/u/TOKEN */
        fun normalize(raw: String): String? {
            val s = raw.trim().trimEnd('/')
            val m = Regex("""(https?://[^/\s]+)(?:/me|/u)/([A-Za-z0-9_\-]+)""").find(s) ?: return null
            return "${m.groupValues[1]}/u/${m.groupValues[2]}"
        }
    }
}
