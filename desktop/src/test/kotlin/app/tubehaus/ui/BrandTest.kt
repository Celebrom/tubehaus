package app.tubehaus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Celevision, the name TubeHaus+ goes by: in the texts, and drawn (pictures of it in build/brand) */
class BrandTest {
    @Test fun theAppGoesByItsNameAndTheProjectKeepsIts() {
        assertEquals("What Celevision learned about you", branded("What TubeHaus learned about you", "What TubeHaus learned about you"))
        assertEquals("une nouvelle version de Celevision", branded("a newer TubeHaus+", "une nouvelle version de TubeHaus+"))
        assertEquals("TubeHaus 1.5", branded("TubeHaus 1.5", "TubeHaus 1.5"))
        assertEquals("Soutenir TubeHaus", branded("Support TubeHaus", "Soutenir TubeHaus"))
    }

    private fun save(name: String, bytes: ByteArray) = File("build/brand").apply { mkdirs() }.resolve(name).writeBytes(bytes)

    @Test fun theLogoAndTheOpeningAreDrawn() {
        val logo = ImageComposeScene(700, 300, Density(3f)) {
            Column {
                for (scheme in listOf(darkColorScheme(), lightColorScheme())) MaterialTheme(scheme) {
                    Box(Modifier.fillMaxWidth().background(scheme.background).padding(14.dp)) { Logo(); HouseMark(Modifier.padding(start = 160.dp).size(22.dp)) }
                }
            }
        }
        try { save("logo.png", logo.render().encodeToData()!!.bytes) } finally { logo.close() }
        var ended = false
        val intro = ImageComposeScene(822, 600, Density(2f)) { MaterialTheme(darkColorScheme()) { BrandIntro(false) { ended = true } } }
        try {
            for (ms in 0..6000 step 16) {
                val i = intro.render(ms * 1_000_000L)
                if (ms % 160 == 0 && ms <= 2400) save("intro-%04d.png".format(ms), i.encodeToData()!!.bytes)
                Thread.sleep(8)
            }
            assertTrue("the opening gives way to the page", ended)
        } finally { intro.close() }
    }
}
