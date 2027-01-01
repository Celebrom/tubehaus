package app.tubehaus.ui.sideways

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs

/**
 * Celevision: Compose's detectHorizontalDragGestures, except that it takes the drag only when the finger has gone
 * more sideways than up or down since it came down. Compose's own one starts as soon as the sideways part passes
 * the slop, so a quick pull down on the video that drifts a little sideways in its first frame became a seek
 * instead of folding the video into the mini player. A mostly vertical drag is left alone, for the sheet around it.
 * Same signature, so PlayerControls only swaps the import.
 */
suspend fun PointerInputScope.detectHorizontalDragGestures(
    onDragStart: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onHorizontalDrag: (change: PointerInputChange, dragAmount: Float) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    var overSlop = 0f
    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
        val moved = change.position - down.position
        if (abs(moved.x) > abs(moved.y)) { change.consume(); overSlop = over }
    }
    if (drag != null) {
        onDragStart(drag.position)
        onHorizontalDrag(drag, overSlop)
        if (horizontalDrag(drag.id) { onHorizontalDrag(it, it.positionChange().x) }) onDragEnd() else onDragCancel()
    }
}
