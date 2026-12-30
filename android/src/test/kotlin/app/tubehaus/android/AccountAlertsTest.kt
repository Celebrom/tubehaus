package app.tubehaus.android

import app.tubehaus.data.ServerAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountAlertsTest {
    private val me = ServerAccount("me", 1, true)
    private val ann = ServerAccount("ann", 10, false)

    @Test
    fun aNewAccountIsToldOnce() {
        val (first, a) = AccountAlerts.step(null, "https://s", listOf(me, ann))
        assertTrue(first.isEmpty())
        val bob = ServerAccount("bob", 20, false)
        val (fresh, b) = AccountAlerts.step(a, "https://s", listOf(me, ann, bob))
        assertEquals(listOf(bob), fresh)
        assertTrue(AccountAlerts.step(b, "https://s", listOf(me, ann, bob)).first.isEmpty())
    }

    @Test
    fun aNameTakenAgainIsNewsAndAnotherServerIsNot() {
        val (_, a) = AccountAlerts.step(null, "https://s", listOf(me, ann))
        val again = ServerAccount("ann", 30, false)
        assertEquals(listOf(again), AccountAlerts.step(a, "https://s", listOf(me, again)).first)
        assertTrue(AccountAlerts.step(a, "https://other", listOf(me, again)).first.isEmpty())
    }
}
