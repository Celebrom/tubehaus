package app.tubehaus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshotFlow

/** what a page loaded, in AppState.keptPages for as long as Back can return to the page */
internal data class PageKey(val screen: Screen, val part: String = "")

/**
 * TubeHaus+: a page left for a video (or another page, or another tab) comes back as it was: its scroll and what
 * was typed and picked on it. Only a phone's watch sheet left the page standing; with the floating mini player, on
 * a tablet or a computer the page was built again, from the top. A page Back can no longer return to is forgotten,
 * so opened anew it starts at the top. Kept for as long as the app runs, not across its starts.
 */
internal class Places(val registry: SaveableStateRegistry) {
    lateinit var holder: SaveableStateHolder
    val seen = HashSet<Pair<Int, Screen>>()

    @Composable
    fun Keep(round: Int, cur: Screen, page: @Composable () -> Unit) {
        // built again for a refresh (F5) or another person (another round): nothing of before
        seen.add(round to cur)
        CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { holder.SaveableStateProvider(round to cur) { page() } }
    }
}

/** once for the window, outside what is built anew for each page */
@Composable
internal fun rememberPlaces(app: AppState): Places {
    val places = remember { Places(SaveableStateRegistry(null) { true }) }
    CompositionLocalProvider(LocalSaveableStateRegistry provides places.registry) { places.holder = rememberSaveableStateHolder() }
    LaunchedEffect(places) {
        snapshotFlow { app.reload.value to app.stack.toList() }.collect { (now, _) ->
            val back = app.returnable()
            places.seen.filter { it.first != now || it.second !in back }.forEach { places.holder.removeState(it); places.seen.remove(it) }
            app.keptPages.keys.removeAll { it is PageKey && it.screen !in back }
        }
    }
    return places
}
