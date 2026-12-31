package app.tubehaus.ui

import app.tubehaus.data.Meta
import org.junit.Test
import org.junit.Assert.assertEquals

class LaterIdsTest {
    @Test fun itFollowsTheList() {
        val a = listOf(Meta("a", "A"), Meta("b", "B"))
        assertEquals(setOf("a", "b"), LaterIds.of(a))
        assertEquals("taken off the list", setOf("b"), LaterIds.of(a.drop(1)))
        assertEquals(emptySet<String>(), LaterIds.of(emptyList()))
    }
}
