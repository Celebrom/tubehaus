package app.tubehaus.rec

import app.tubehaus.data.Store
import app.tubehaus.data.feedLengths
import app.tubehaus.engine.Video
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

/** a card of Subscriptions has its length when it is drawn: from the server's feed, and kept between starts */
class LengthsKeptTest {
    @Test fun theServersFeedHasThem() = assertEquals(
        mapOf("lenServer01" to 635),
        feedLengths("""{"items":[{"id":"lenServer01","title":"a","len":635},{"id":"lenServer02","len":0},{"id":"lenServer03"},{"id":"bad","len":9},{"id":"lenServer04","len":null}]}"""),
    )

    @Test fun keptBetweenStarts() {
        val dir = Files.createTempDirectory("lengths").toOkioPath()
        val one = Store(dir)
        Lengths.keepIn(one.lengths)
        Lengths.learn(mapOf("lenKept0001" to 61))
        one.lengths.flushNow()
        Lengths.known.remove("lenKept0001")
        Lengths.keepIn(Store(dir).lengths)
        assertEquals(61, Lengths.of(Video("lenKept0001", "t")))
    }

    @Test fun theOldestGoFirst() {
        assertEquals(listOf("b", "a"), lengthsKept(mapOf("a" to 1, "b" to 2), mapOf("a" to 3)).keys.toList())
        assertEquals(listOf("b", "c"), lengthsKept(mapOf("a" to 1, "b" to 2), mapOf("c" to 3), max = 2).keys.toList())
    }
}
