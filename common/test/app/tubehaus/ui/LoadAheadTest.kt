package app.tubehaus.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LoadAheadTest {
    @Test fun theComingOnesFirstThenTheOnesBehind() = assertEquals(listOf(6, 7, 8, 2, 1, 0), aheadOf(3, 5, 100, 3))
    @Test fun staysInsideTheList() {
        assertEquals(listOf(4), aheadOf(0, 3, 5, 10))
        assertEquals(emptyList<Int>(), aheadOf(0, 4, 5, 10))
    }
    @Test fun offAsksNothing() = assertEquals(emptyList<Int>(), aheadOf(0, 3, 50, 0))
}
