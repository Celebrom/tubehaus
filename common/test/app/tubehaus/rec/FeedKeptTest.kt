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

class FeedKeptTest {
    @Test fun theLastFeedShowsAfterARestart() = runBlocking {
        val dir = Files.createTempDirectory("feed-kept").toOkioPath()
        val store = Store(dir)
        val a = "UC" + "a".repeat(22); val b = "UC" + "b".repeat(22); val t = Sys.nowMs() / 1000
        store.lib.update { it.copy(subs = mapOf(a to Sub("A", "pic"), b to Sub("B"))) }
        fun v(id: String, c: String, at: Long) = Video(id, id, "x", c, publishedAt = at)
        fun feed(read: (String) -> List<Video>) = Feed(store, readFeed = { read(it) }, readLiveTab = { error("none") }, feedFile = dir / "f.json")
        val one = feed { c -> if (c == a) listOf(v("a1", a, t - 100)) else listOf(v("b1", b, t - 200)) }
        assertEquals(emptyList<Video>(), one.last())
        one.all()
        // opened again: there at once, before any read, and the rest of the app still knows nothing was read
        val two = feed { c -> if (c == a) listOf(v("a2", a, t - 10)) else error("503") }
        assertEquals(listOf("a1", "b1"), two.last().map { it.id })
        assertEquals("pic", two.last()[0].avatar)
        assertEquals(emptyList<Video>(), two.cached())
        // b doesn't answer: its videos stay, now and after another restart
        assertEquals(listOf("a2", "b1"), two.all().map { it.id })
        assertEquals(listOf("a2", "b1"), feed { error("503") }.last().map { it.id })
        // unsubscribed: gone
        store.lib.update { it.copy(subs = it.subs - b) }
        assertEquals(listOf("a2"), feed { error("503") }.last().map { it.id })
    }
}
