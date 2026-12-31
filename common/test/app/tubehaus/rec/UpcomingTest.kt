package app.tubehaus.rec

import app.tubehaus.data.feedStates
import app.tubehaus.engine.Video
import app.tubehaus.ui.subline
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** a premiere or planned stream says when it starts, one that is on says LIVE, and both end when the server says so */
class UpcomingTest {
    @After fun none() = Upcoming.learn(Upcoming.States())

    @Test fun fromTheServersFeed() {
        val s = feedStates("""{"items":[{"id":"a","upcoming":true,"premiereTimestamp":1798822800},{"id":"b","upcoming":true},{"id":"c","live":true,"len":0},{"id":"d","len":5,"live":false}]}""")
        assertEquals(mapOf("a" to 1798822800L, "b" to 0L), s.starts)
        assertEquals(setOf("c"), s.live)
    }

    @Test fun theLineUnderTheTitle() {
        val v = Video("a", "t", "Chan", views = 12, publishedAt = 1_700_000_000)
        assertTrue("12" in v.subline(false))
        Upcoming.learn(Upcoming.States(mapOf("a" to 1798822800L)))
        assertTrue(v.subline(false).startsWith("Chan · Starts "))
        assertFalse("ago" in v.subline(false))
        Upcoming.learn(Upcoming.States(mapOf("a" to 0L)))
        assertEquals("Chan · Not started yet", v.subline(false))
        Upcoming.learn(Upcoming.States(live = setOf("a")))
        assertTrue(v.subline(false).endsWith("LIVE"))
        Upcoming.learn(Upcoming.States())
        assertTrue("12" in v.subline(false))
    }
}
