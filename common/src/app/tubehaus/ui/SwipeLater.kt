package app.tubehaus.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tubehaus.engine.Video
import kotlinx.coroutines.launch

/** Celevision: the pages where a video swiped left goes to Watch later (Home and Subscriptions) */
internal val LocalSwipeLater = staticCompositionLocalOf { false }

/** how far left a video of width [w] has to be pulled before letting go saves it */
internal fun swipePast(dx: Float, w: Int): Boolean = -dx > w * 0.3f

/** a drag that starts at the right edge is Android's own Back gesture, not the video's */
internal fun swipeFromEdge(x: Float, w: Int, edge: Float): Boolean = x > w - edge

/** [content], a video of a list, pulled left on a touch screen to save it to Watch later; it slides back after */
@Composable
internal fun SwipeLater(v: Video, app: AppState, content: @Composable () -> Unit) {
    val s by app.store.settings.state.collectAsState()
    if (!LocalSwipeLater.current || !app.platform.touch || app.platform.tv || !s.swipeLater) { content(); return }
    val haptic = LocalHapticFeedback.current
    val scope = rememberQuietScope()
    val dx = remember { Animatable(0f) }
    var armed by remember { mutableStateOf(false) }
    val video by rememberUpdatedState(v)
    val c = MaterialTheme.colorScheme
    val grow by animateFloatAsState(if (armed) 1.2f else 1f, spring(0.5f, 600f))
    Box(Modifier.fillMaxWidth().clipToBounds()) {
        if (dx.value != 0f) Box(
            Modifier.matchParentSize().background(if (armed) c.primary else c.primaryContainer), contentAlignment = Alignment.CenterEnd,
        ) {
            val on = if (armed) c.onPrimary else c.onPrimaryContainer
            Row(Modifier.padding(horizontal = 22.dp).graphicsLayer { scaleX = grow; scaleY = grow }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Sym.WatchLater.fill, null, tint = on)
                Text(tr("Watch later"), color = on, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
            }
        }
        Box(Modifier.fillMaxWidth().graphicsLayer { translationX = dx.value }.drawBehind { if (dx.value != 0f) drawRect(c.background) }
            .pointerInput(Unit) {
                var pulled = 0f
                var edge = false
                detectHorizontalDragGestures(
                    onDragStart = { o -> pulled = 0f; edge = swipeFromEdge(o.x, size.width, 32.dp.toPx()) },
                    onDragEnd = {
                        if (!edge && swipePast(pulled, size.width)) saveLater(app, video)
                        armed = false
                        scope.launch { dx.animateTo(0f, spring(0.8f, 500f)) }
                    },
                    onDragCancel = { armed = false; scope.launch { dx.animateTo(0f) } },
                ) { ch, d ->
                    if (edge) return@detectHorizontalDragGestures
                    ch.consume()
                    pulled = (pulled + d).coerceIn(-size.width * 0.6f, 0f)
                    val to = pulled
                    scope.launch { dx.snapTo(to) }
                    val past = swipePast(pulled, size.width)
                    if (past != armed) { armed = past; haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }
                }
            }) { content() }
    }
}

private fun saveLater(app: AppState, v: Video) {
    if (app.store.inList("wl", v.id)) { app.toast(tr("Already in Watch later")); return }
    app.store.setInList("wl", v, true)
    app.toast(tr("Saved to Watch later"), tr("Undo")) { app.store.setInList("wl", v, false) }
}
