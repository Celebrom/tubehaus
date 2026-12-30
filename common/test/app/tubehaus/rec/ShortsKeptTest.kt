package app.tubehaus.rec

import app.tubehaus.data.Store
import app.tubehaus.data.Sub
import app.tubehaus.engine.Sys
import app.tubehaus.engine.Video
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

class ShortsKeptTest {
    @Test fun shortsStayWhileRssIsDownAndAfterARestart() = runBlocking {
        val dir = Files.createTempDirectory("shorts-kept")
        val store = Store(dir.toOkioPath())
        val a = "UC" + "a".repeat(22); val b = "UC" + "b".repeat(22); val t = Sys.nowMs() / 1000
        store.lib.update { it.copy(subs = mapOf(a to Sub("A"), b to Sub("B"))) }
        fun s(id: String, c: String, at: Long) = Video(id, id, "x", c, publishedAt = at, short = true)
        fun feed(up: Boolean, server: List<Video> = emptyList()) = Feed(store, readFeed = { c ->
            if (!up) listOf(Video("v$c", "video", "x", c, publishedAt = t - 50))
            else if (c == a) listOf(s("a1", a, t - 100), s("a2", a, t - 300)) else listOf(s("b1", b, t - 200))
        }, readLiveTab = { error("none") }, readShorts = { server }, shortsFile = dir.toOkioPath() / "s.json")
        assertEquals(listOf("a1", "b1", "a2"), feed(true).all().filter { it.short }.map { it.id })
        val later = feed(false, listOf(s("b2", b, t - 10), s("zz", "UC" + "z".repeat(22), t)))
        assertEquals(listOf("b2", "a1", "b1", "a2"), later.all().filter { it.short }.map { it.id })
        assertEquals(listOf("b2", "a1", "b1", "a2"), later.cached().filter { it.short }.map { it.id })
    }
}
