package app.tubehaus.data

import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class StartSettingsTest {
    private fun dir(): File = Files.createTempDirectory("tubehaus-start").toFile()

    @Test
    fun aNewInstallStartsWithOurs() {
        val s = Store(dir().toOkioPath()).settings.value
        assertEquals(startSettings(), s)
        assertFalse(s.hideShorts)
        assertTrue(s.haptics)
        assertEquals("", s.startTab)
        assertEquals(1f, s.speed)
    }

    @Test
    fun anInstallThatHasSettingsKeepsThem() {
        val d = dir()
        File(d, "settings.json").writeText("{\"welcomed\":true}")
        assertEquals(Settings(welcomed = true), Store(d.toOkioPath()).settings.value)
    }

    @Test
    fun whatIsChangedBackIsKept() {
        val d = dir()
        val a = Store(d.toOkioPath())
        a.settings.update { it.copy(corners = 100, autoplay = true, welcomed = true) }
        a.settings.saveNow()
        val b = Store(d.toOkioPath()).settings.value
        assertEquals(100, b.corners)
        assertTrue(b.autoplay)
        assertTrue(b.compactList)
        assertFalse(b.swipeGestures)
    }
}
