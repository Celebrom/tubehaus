package app.tubehaus.data

import app.tubehaus.engine.at
import app.tubehaus.engine.str
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Celevision (Settings → Celevision → Same settings as the website): the settings the app and the server's web page both
 * have, kept the same through the account (GET and POST /yt/settings, the site's y/accountsettings.js). Each is compared
 * as a short text in the site's words; [Settings.siteBase] is what both sides last had, so a change on either one is told
 * from an old value on the other.
 */
internal object SiteSettings {
    private val TABS = mapOf("" to "home", "subs" to "subs", "wl" to "wl", "library" to "you")

    /** this device's, by the site's names */
    fun of(s: Settings): Map<String, String> = mapOf(
        "startTab" to (TABS[s.startTab] ?: "home"),
        "hideShorts" to "${s.hideShorts}",
        "homeShorts" to "${"shorts" !in s.homeHidden}",
        "hideShortsSubs" to "${s.hideShortsSubs}",
        "swipeLater" to "${s.swipeLater}",
        "loadAhead" to "${s.loadAhead}",
        "speed" to number(s.speed.toDouble()),
        "speedPerChannel" to "${s.speedPerChannel}",
        "autoplay" to "${s.autoplay}",
        "hideMusic" to "${s.hideMusicTab}",
        "corners" to if (s.corners == 0) "square" else "round",
        "theme" to when (s.dark) { 1 -> "light"; 2, 3 -> "dark"; else -> "system" },
    )

    private fun number(x: Double): String { val n = kotlin.math.round(x * 100) / 100; return if (n == n.toLong().toDouble()) "${n.toLong()}" else "$n" }

    /** the site's values this app can follow; one it doesn't know (a newer site's) is left out */
    fun read(o: JsonObject): Map<String, String> = o.mapNotNull { (k, v) -> text(k, v)?.let { k to it } }.toMap()

    private fun text(k: String, v: JsonElement): String? {
        val p = (v as? JsonPrimitive)?.takeIf { it != JsonNull } ?: return null
        return when (k) {
            "hideShorts", "homeShorts", "hideShortsSubs", "swipeLater", "speedPerChannel", "autoplay", "hideMusic" -> p.booleanOrNull?.toString()
            "loadAhead" -> p.doubleOrNull?.takeIf { it in 0.0..100.0 }?.let { number(it) }?.takeIf { '.' !in it }
            "speed" -> p.doubleOrNull?.takeIf { it in 0.25..8.0 }?.let(::number)
            "startTab" -> p.contentOrNull?.takeIf { it in TABS.values }
            "corners" -> p.contentOrNull?.takeIf { it == "square" || it == "round" }
            // the site's glass themes are its own: here the dark or the light one
            "theme" -> when (p.contentOrNull) { "system" -> "system"; "light", "spatial-light" -> "light"; "dark", "spatial" -> "dark"; else -> null }
            else -> null
        }
    }

    fun json(m: Map<String, String>): JsonObject = JsonObject(m.mapValues { (k, v) ->
        when (k) { "speed", "loadAhead" -> JsonPrimitive(v.toDouble().let { if (it == it.toLong().toDouble()) it.toLong() else it }); "startTab", "corners", "theme" -> JsonPrimitive(v); else -> JsonPrimitive(v == "true") }
    })

    /** [take]: the account's values to use here; [send]: the ones changed here, or that the account hasn't got */
    data class Plan(val take: Map<String, String>, val send: Map<String, String>)

    fun plan(base: Map<String, String>, mine: Map<String, String>, theirs: Map<String, String>): Plan {
        val take = HashMap<String, String>(); val send = HashMap<String, String>()
        for ((k, m) in mine) {
            val b = base[k]; val t = theirs[k]
            when {
                t == m -> {}
                t == null || b != null && m != b -> send[k] = m
                else -> take[k] = t
            }
        }
        return Plan(take, send)
    }

    /** [s] with [take]; what the app divides finer (how round, which dark) stays when it already fits */
    fun apply(s: Settings, take: Map<String, String>): Settings {
        var o = s
        for ((k, v) in take) if (of(o)[k] != v) o = when (k) {
            "startTab" -> o.copy(startTab = TABS.entries.first { it.value == v }.key)
            "hideShorts" -> o.copy(hideShorts = v == "true")
            "homeShorts" -> o.copy(homeHidden = if (v == "true") o.homeHidden - "shorts" else o.homeHidden + "shorts")
            "hideShortsSubs" -> o.copy(hideShortsSubs = v == "true")
            "swipeLater" -> o.copy(swipeLater = v == "true")
            "loadAhead" -> o.copy(loadAhead = v.toInt())
            "speed" -> o.copy(speed = v.toFloat())
            "speedPerChannel" -> o.copy(speedPerChannel = v == "true")
            "autoplay" -> o.copy(autoplay = v == "true")
            "hideMusic" -> o.copy(hideMusicTab = v == "true")
            "corners" -> o.copy(corners = if (v == "square") 0 else 100)
            "theme" -> o.copy(dark = when (v) { "light" -> 1; "dark" -> 2; else -> 0 })
            else -> o
        }
        return o
    }

    /** the switch, for the main profile only: another person's settings on this device aren't the account's */
    fun on(s: Settings) = s.siteSettings && s.profile.isEmpty() && s.server.isNotEmpty() && !s.serverPublic

    /** one round with the server; [get] and [post] ask its /yt/settings */
    suspend fun sync(store: Store, get: suspend () -> String, post: suspend (String) -> Unit) {
        if (!on(store.settings.value)) return
        val d = storeJson.parseToJsonElement(get())
        val theirs = read(d.at("settings") as? JsonObject ?: return)
        val who = "u:" + d.at("user").str.orEmpty()
        var send = emptyMap<String, String>()
        store.settings.update { s ->
            send = emptyMap()
            when {
                !on(s) -> s
                // another account since: its settings aren't mixed with the last one's, the switch waits to be asked again
                s.siteOwner.isNotEmpty() && s.siteOwner != who -> s.copy(siteSettings = false, siteOwner = "", siteBase = emptyMap())
                else -> {
                    val p = plan(s.siteBase, of(s), theirs)
                    send = p.send
                    val now = apply(s, p.take)
                    now.copy(siteOwner = who, siteBase = s.siteBase + (of(now) - p.send.keys))
                }
            }
        }
        if (send.isEmpty()) return
        post(JsonObject(mapOf("set" to json(send))).toString())
        store.settings.update { if (on(it)) it.copy(siteBase = it.siteBase + send) else it }
    }
}
