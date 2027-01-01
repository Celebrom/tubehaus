package app.tubehaus.data

import app.tubehaus.engine.at
import app.tubehaus.engine.str
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/** Celevision: a playlist's own speed ([Settings.plSpeed]), the same in the app and on the website: "plSpeed" in the account's
 *  /yt/settings, {"<playlist id>": 1.5}. No entry: its videos start at their usual speed. */
internal object ListSpeeds {
    /** the site's name for a list of this app */
    fun key(list: String): String = when (list) { "wl" -> "WL"; "likes" -> "LL"; else -> list.removePrefix("VL") }

    /** a mix is made anew each time: nothing to keep for it */
    fun keeps(list: String): Boolean = list.isNotEmpty() && !key(list).startsWith("RD")

    fun with(s: Settings, list: String, x: Float?): Settings =
        s.copy(plSpeed = if (x == null) s.plSpeed - key(list) else s.plSpeed + (key(list) to x))

    fun read(e: JsonElement?): Map<String, Float> = (e as? JsonObject)?.mapNotNull { (k, v) ->
        (v as? JsonPrimitive)?.doubleOrNull?.takeIf { it in 0.25..8.0 }?.let { k to it.toFloat() }
    }?.toMap().orEmpty()

    /** each playlist on its own: changed here since [base], this device's; else the account's */
    fun merge(base: Map<String, Float>, mine: Map<String, Float>, theirs: Map<String, Float>): Map<String, Float> =
        (mine.keys + theirs.keys).mapNotNull { k -> (if (mine[k] != base[k]) mine[k] else theirs[k])?.let { k to it } }.toMap()

    fun on(s: Settings) = s.profile.isEmpty() && s.server.isNotEmpty() && !s.serverPublic

    suspend fun sync(store: Store, get: suspend () -> String, post: suspend (String) -> Unit) {
        if (!on(store.settings.value)) return
        val d = storeJson.parseToJsonElement(get())
        val theirs = read((d.at("settings") as? JsonObject ?: return)["plSpeed"])
        val who = "u:" + d.at("user").str.orEmpty()
        var all = theirs
        store.settings.update { s ->
            all = theirs
            if (!on(s)) return@update s
            // another account since: the last one's speeds aren't this one's
            all = if (s.plSpeedOwner.isNotEmpty() && s.plSpeedOwner != who) theirs else merge(s.plSpeedBase, s.plSpeed, theirs)
            s.copy(plSpeed = all, plSpeedBase = theirs, plSpeedOwner = who)
        }
        if (all == theirs) return
        post(JsonObject(mapOf("set" to JsonObject(mapOf("plSpeed" to JsonObject(all.mapValues { JsonPrimitive(it.value.toString().toDouble()) }))))).toString())
        store.settings.update { if (it.plSpeedOwner == who) it.copy(plSpeedBase = all) else it }
    }
}
