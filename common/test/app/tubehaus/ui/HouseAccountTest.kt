package app.tubehaus.ui

import app.tubehaus.data.signUpProblem
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class HouseAccountTest {
    @Test
    fun namesAreKeptAsTheServerKeepsThem() {
        assertEquals("ariane", accountName(" Ariane "))
        assertNull(accountProblem("ariane", "longenough"))
        assertEquals("badName", accountProblem("zo\u00e9", "longenough"))
        assertEquals("badName", accountProblem("al", "longenough"))
        assertEquals("shortPassword", accountProblem("ariane", "short"))
    }

    @Test
    fun theServersRefusalsAreKnown() {
        assertEquals("nameTaken", signUpProblem("{\"error\": \"That user name is taken\"}"))
        assertEquals("full", signUpProblem("{\"error\": \"This server is not taking new accounts right now\"}"))
        assertEquals("tooMany", signUpProblem("{\"error\": \"Too many new accounts from your network. Please try again later\"}"))
        assertNull(signUpProblem("<html>"))
    }
}
