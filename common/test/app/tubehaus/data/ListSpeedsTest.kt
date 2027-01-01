package app.tubehaus.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

/** Celevision: the playlists' own speeds, shared with the website through the account */
class ListSpeedsTest {
    private var server: JsonElement = JsonObject(emptyMap())
    private var channels: JsonElement = JsonObject(emptyMap())
    private var user = "me"
    private var down = false
    private var posts = 0
    private fun phone() = Store(Files.createTempDirectory("pl").toOkioPath()).also { st -> st.settings.update { it.copy(server = "https://x.example") } }
    private fun round(st: Store) = runBlocking {
        ListSpeeds.sync(st, { JsonObject(mapOf("user" to JsonPrimitive(user), "settings" to JsonObject(mapOf("plSpeed" to server, "chSpeed" to channels)))).toString() }) {
            if (down) error("down")
            posts++; val set = storeJson.parseToJsonElement(it).jsonObject["set"]!!.jsonObject
            set["plSpeed"]?.let { server = it }; set["chSpeed"]?.let { channels = it }
        }
    }
    private fun Store.set(list: String, x: Float?) = settings.update { ListSpeeds.with(it, list, x) }
    private fun Store.now() = settings.value.plSpeed

    @Test fun twoDevicesAndTheSite() {
        val a = phone(); val b = phone()
        a.set("HPmusic", 1f); round(a); round(b)
        assertEquals(mapOf("HPmusic" to 1f), b.now())
        // each changes another playlist: both stay
        a.set("wl", 1.15f); b.set("HPother", 2f); round(a); round(b); round(a)
        val all = mapOf("HPmusic" to 1f, "WL" to 1.15f, "HPother" to 2f)
        assertEquals(all, a.now()); assertEquals(all, b.now()); assertEquals(all, ListSpeeds.read(server))
        val n = posts; round(a); round(b); assertEquals(n, posts)
        // back to the default on the site
        server = JsonObject(server.jsonObject - "HPother"); round(a); assertEquals(all - "HPother", a.now())
        // and here
        a.set("HPmusic", null); round(a); round(b); assertEquals(mapOf("WL" to 1.15f), b.now())
    }

    @Test fun theChannelsToo() {
        // both had some before the account kept them
        val a = phone(); val b = phone()
        a.settings.update { it.copy(channelSpeed = mapOf("UCa" to 2f)) }; b.settings.update { it.copy(channelSpeed = mapOf("UCb" to 1.15f)) }
        round(a); round(b); round(a)
        val both = mapOf("UCa" to 2f, "UCb" to 1.15f)
        assertEquals(both, a.settings.value.channelSpeed); assertEquals(both, b.settings.value.channelSpeed); assertEquals(both, ListSpeeds.read(channels))
        // "Forget the channel speeds" on one: gone everywhere, and it stays so
        a.settings.update { it.copy(channelSpeed = emptyMap()) }; round(a); round(b); round(a)
        assertEquals(emptyMap<String, Float>(), b.settings.value.channelSpeed); assertEquals(emptyMap<String, Float>(), ListSpeeds.read(channels))
    }

    @Test fun aFailedSendIsTriedAgain() {
        val a = phone(); a.set("HPx", 1f); down = true
        runCatching { round(a) }
        down = false; round(a)
        assertEquals(mapOf("HPx" to 1f), ListSpeeds.read(server))
    }

    @Test fun anotherAccountHasItsOwn() {
        val a = phone(); a.set("HPx", 1f); round(a)
        user = "you"; server = JsonObject(mapOf("HPy" to JsonPrimitive(2))); round(a)
        assertEquals(mapOf("HPy" to 2f), a.now()); assertEquals(mapOf("HPy" to 2f), ListSpeeds.read(server))
    }
}
