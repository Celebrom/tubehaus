package app.tubehaus.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import app.tubehaus.data.Store
import app.tubehaus.engine.Caption
import app.tubehaus.engine.Stream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.swing.SwingUtilities

/** Celevision: Share with a server connected shows both links, and the one tapped is the one sent */
@OptIn(ExperimentalComposeUiApi::class)
class ShareChoiceDrawnTest {
    @get:Rule val tmp = TemporaryFolder()

    private object Silent : VideoPlayer {
        override val state = MutableStateFlow(PlayerState())
        override fun load(s: Stream, o: PlayOptions) {}
        override fun play() {}
        override fun pause() {}
        override fun seekTo(ms: Long) {}
        override fun setSpeed(x: Float) {}
        override fun setHeight(h: Int) {}
        override fun setCaptions(c: Caption?, translateTo: String?) {}
        override fun setLoop(on: Boolean) {}
        override fun stop() {}
        @Composable override fun View(modifier: Modifier) {}
    }

    private class Device(dir: File) : Platform {
        val sent = mutableListOf<String>()
        override val name = "desktop"
        override val dataDir = dir.toOkioPath()
        override val cacheDir = dataDir
        override val touch = true
        override val player = Silent
        override fun share(title: String, url: String) = sent.add(url)
        override fun openExternal(url: String) {}
        override fun saveFile(name: String, mime: String, bytes: ByteArray, done: (Boolean) -> Unit) {}
        override fun openTextFile(done: (String?) -> Unit) {}
        override fun setFullscreen(on: Boolean) {}
    }

    private fun <T> ui(f: () -> T): T {
        var r: Result<T>? = null
        SwingUtilities.invokeAndWait { r = runCatching(f) }
        return r!!.getOrThrow()
    }

    /** what is sent after Share on a video, with a tap [up] pixels from the bottom of the sheet */
    private fun tap(up: Float, settings: (app.tubehaus.data.Settings) -> app.tubehaus.data.Settings = { it }): List<String> {
        val device = Device(tmp.newFolder())
        val app = ui { AppState(device, Store(tmp.newFolder().toOkioPath())) }
        app.store.settings.update { settings(it.copy(server = "https://home.test")) }
        var t = 0L
        val scene = ui { ImageComposeScene(400, 600, Density(1f), Dispatchers.Main) { TubeTheme(2) { app.shareAsk?.let { ShareChoice(app, it) } } } }
        fun frames(n: Int) = repeat(n) { ui { t += 16_000_000; scene.render(t).close() }; Thread.sleep(4) }
        try {
            ui { app.share("A video", app.videoLink("aaaaaaaaaaa")) }
            frames(80)
            System.getenv("SHARE_PICTURE")?.let { p -> ui { File(p).writeBytes(scene.render(t).encodeToData()!!.bytes) } }
            val at = Offset(200f, 600f - up)
            ui { scene.sendPointerEvent(PointerEventType.Press, at, type = PointerType.Touch) }
            frames(3)
            ui { scene.sendPointerEvent(PointerEventType.Release, at, type = PointerType.Touch) }
            frames(20)
            if (device.sent.isNotEmpty()) assertNull(app.shareAsk)
            return device.sent
        } finally { ui { scene.close(); app.scope.cancel() } }
    }

    @Test fun youTubesLink() = assertEquals(listOf("https://youtu.be/aaaaaaaaaaa"), tap(110f))
    @Test fun theServersLink() = assertEquals(listOf("https://home.test/watch?v=aaaaaaaaaaa"), tap(45f))
    @Test fun notAskedWithYouTubeLinksChosen() = assertEquals(listOf("https://youtu.be/aaaaaaaaaaa"), tap(300f) { it.copy(shareYouTube = true) })
}
