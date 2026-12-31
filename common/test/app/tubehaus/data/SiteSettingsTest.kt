package app.tubehaus.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.nio.file.Files

/** Celevision: the settings the app and the website share, through the account */
class SiteSettingsTest {
    private val server = HashMap<String, JsonElement>()
    private var user = "me"
    private var down = false
    private var posts = 0
    private fun phone(s: Settings) = Store(Files.createTempDirectory("site").toOkioPath()).also { st -> st.settings.update { s.copy(siteSettings = true, server = "https://x.example") } }
    private fun round(st: Store) = runBlocking {
        SiteSettings.sync(st, { JsonObject(mapOf("user" to JsonPrimitive(user), "settings" to JsonObject(server.toMap()))).toString() }) {
            if (down) error("down")
            posts++; server += storeJson.parseToJsonElement(it).jsonObject["set"]!!.jsonObject
        }
    }
    private fun site(json: String) { server += storeJson.parseToJsonElement(json).jsonObject }

    @Test fun bothWays() {
        site("""{"startTab":"you","speed":1.5,"corners":"square","theme":"spatial","hideMusic":true,"quality":"720"}""")
        val a = phone(Settings(speed = 2f, loadAhead = 20, dark = 3))
        round(a)
        val s = a.settings.value
        assertEquals(listOf<Any>("library", 1.5f, 0, 3, true, 20), listOf(s.startTab, s.speed, s.corners, s.dark, s.hideMusicTab, s.loadAhead))
        assertEquals(JsonPrimitive(20), server["loadAhead"])
        assertEquals(JsonPrimitive("spatial"), server["theme"])    // it is dark on both: the site keeps its glass
        val n = posts; round(a); assertEquals(n, posts)
        // changed here
        a.settings.update { it.copy(speed = 1.25f, homeHidden = listOf("shorts")) }; round(a)
        assertEquals(1.25, server["speed"].toString().toDouble(), 0.0)
        assertEquals("false", server["homeShorts"].toString())
        // changed on the site
        site("""{"speed":1,"theme":"light"}"""); round(a)
        assertEquals(1f, a.settings.value.speed)
        assertEquals(1, a.settings.value.dark)
        // changed here while the server didn't answer, and something else there
        down = true; a.settings.update { it.copy(startTab = "wl") }; runCatching { round(a) }
        down = false; site("""{"autoplay":false}"""); round(a)
        assertEquals("\"wl\"", server["startTab"].toString())
        assertFalse(a.settings.value.autoplay)
    }

    @Test fun nonsenseIsLeftOut() {
        site("""{"startTab":"moon","speed":99,"loadAhead":"x","corners":null,"autoplay":"maybe"}""")
        val a = phone(Settings(speed = 1.5f)); round(a)
        assertEquals(1.5f, a.settings.value.speed)
        assertEquals("", a.settings.value.startTab)
    }

    @Test fun offOrAnotherAccount() {
        site("""{"speed":2}""")
        val off = phone(Settings()); off.settings.update { it.copy(siteSettings = false) }; round(off)
        assertEquals(1f, off.settings.value.speed)
        val a = phone(Settings()); round(a)
        user = "you"; server.clear(); round(a)
        assertFalse(a.settings.value.siteSettings)
        assertEquals(emptyMap<String, JsonElement>(), server.toMap())
    }
}
