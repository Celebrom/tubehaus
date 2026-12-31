package app.tubehaus.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import app.tubehaus.data.Store
import app.tubehaus.engine.Caption
import app.tubehaus.engine.Stream
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.swing.SwingUtilities
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.input.pointer.PointerType
import kotlinx.coroutines.Dispatchers
import app.tubehaus.engine.Video
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** Celevision: a finger pulling a video left in Home or Subscriptions saves it to Watch later, without opening it */
@OptIn(ExperimentalComposeUiApi::class)
class SwipeLaterDrawnTest {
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
        override val name = "desktop"
        override val dataDir = dir.toOkioPath()
        override val cacheDir = dataDir
        override val touch = true
        override val player = Silent
        override fun share(title: String, url: String) = false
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

    /** a list of videos on a phone; a finger goes from [from] to [to]; how many are saved, opened, and how far the list went */
    private fun drag(from: Offset, to: Offset, page: Boolean = true, on: Boolean = true, twice: Boolean = false, picture: String? = null): Triple<Int, Boolean, Boolean> {
        val app = ui { AppState(Device(tmp.newFolder()), Store(tmp.newFolder().toOkioPath())) }
        app.store.settings.update { it.copy(swipeLater = on) }
        val list = LazyListState()
        var t = 0L
        val scene = ui {
            ImageComposeScene(400, 600, Density(1f), Dispatchers.Main) {
                TubeTheme(2) {
                    CompositionLocalProvider(LocalSwipeLater provides page, LocalPlatform provides app.platform) {
                        LazyColumn(state = list) { items(30) { n -> Video("swipeLate%02d".format(n), "Video $n", "Channel").let { v -> SwipeLater(v, app) { VideoRow(v, app) } } } }
                    }
                }
            }
        }
        fun frames(n: Int) = repeat(n) { ui { t += 16_000_000; scene.render(t).close() }; Thread.sleep(4) }
        try {
            frames(5)
            repeat(if (twice) 2 else 1) {
                ui { scene.sendPointerEvent(PointerEventType.Press, from, type = PointerType.Touch) }
                for (i in 1..12) { ui { scene.sendPointerEvent(PointerEventType.Move, from + (to - from) * (i / 12f), type = PointerType.Touch) }; frames(1) }
                if (picture != null) ui { File(picture).writeBytes(scene.render(t).encodeToData()!!.bytes) }
                ui { scene.sendPointerEvent(PointerEventType.Release, to, type = PointerType.Touch) }
                frames(40)
            }
            return ui { Triple(app.store.lib.value.wl.size, app.playback.video != null || app.current is Screen.Watch, list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0) }
        } finally { ui { scene.close(); app.scope.cancel() } }
    }

    private val none = Triple(0, false, false)

    @Test fun pulledLeftIsSaved() = assertEquals(Triple(1, false, false), drag(Offset(300f, 150f), Offset(100f, 160f), picture = System.getenv("SWIPE_PICTURE")))
    @Test fun againKeepsItSaved() = assertEquals(Triple(1, false, false), drag(Offset(300f, 150f), Offset(100f, 150f), twice = true))
    @Test fun aSmallPullIsNot() = assertEquals(none, drag(Offset(300f, 150f), Offset(230f, 150f)))
    @Test fun toTheRightIsNot() = assertEquals(none, drag(Offset(100f, 150f), Offset(320f, 150f)))
    @Test fun fromTheRightEdgeIsNot() = assertEquals(none, drag(Offset(395f, 150f), Offset(150f, 150f)))
    @Test fun scrollingStillScrolls() = assertEquals(Triple(0, false, true), drag(Offset(300f, 400f), Offset(270f, 100f)))
    @Test fun otherPagesHaveNoSwipe() = assertEquals(0, drag(Offset(300f, 150f), Offset(100f, 150f), page = false).first)
    @Test fun switchedOffInSettings() = assertEquals(0, drag(Offset(300f, 150f), Offset(100f, 150f), on = false).first)
}
