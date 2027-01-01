package app.tubehaus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Celevision: a link to the server also has YouTube's own address to offer; any other link is not asked about */
class ShareChoiceTest {
    private fun yt(path: String) = shareAsk("t", "http://home.test:3001$path", "http://home.test:3001/")?.youtube

    @Test fun bothAddresses() {
        assertEquals("https://youtu.be/aaaaaaaa-_a", yt("/watch?v=aaaaaaaa-_a"))
        assertEquals("https://www.youtube.com/watch?v=aaaaaaaaaaa&list=RDaaaaaaaaaaa", yt("/watch?v=aaaaaaaaaaa&list=RDaaaaaaaaaaa"))
        assertEquals("https://www.youtube.com/shorts/aaaaaaaaaaa", yt("/shorts/aaaaaaaaaaa"))
        assertEquals("https://www.youtube.com/channel/UC1", yt("/channel/UC1"))
        assertEquals("https://www.youtube.com/playlist?list=PL1", yt("/playlist?list=PL1"))
    }

    @Test fun nothingToAsk() {
        assertNull(shareAsk("t", "https://youtu.be/aaaaaaaaaaa", "http://home.test:3001"))
        assertNull(shareAsk("t", "https://youtu.be/aaaaaaaaaaa", ""))
    }
}
