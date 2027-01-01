package app.tubehaus.ui

import androidx.compose.runtime.Composable

/**
 * TubeHaus+: a place under a video's buttons that something outside the app's screens can fill (the 日本語 mode
 * does, from the Android app: android/NihongoChip.kt). Empty unless set: nothing shows.
 */
object WatchExtras {
    var slot: (@Composable (videoId: String) -> Unit)? = null
}
