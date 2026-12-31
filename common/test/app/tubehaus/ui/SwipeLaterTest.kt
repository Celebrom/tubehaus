package app.tubehaus.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** a video swiped left into Watch later: far enough, leftwards only, and never Android's Back gesture */
class SwipeLaterTest {
    @Test fun farEnoughToTheLeft() {
        assertTrue(swipePast(-400f, 1000))
        assertFalse(swipePast(-200f, 1000))
        assertFalse(swipePast(400f, 1000))
    }

    @Test fun theRightEdgeIsBack() {
        assertTrue(swipeFromEdge(990f, 1000, 80f))
        assertFalse(swipeFromEdge(700f, 1000, 80f))
        assertFalse(swipeFromEdge(10f, 1000, 80f))
    }
}
