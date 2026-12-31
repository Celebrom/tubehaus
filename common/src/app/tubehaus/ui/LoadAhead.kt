package app.tubehaus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import app.tubehaus.engine.Item
import app.tubehaus.engine.Video
import app.tubehaus.rec.Lengths
import app.tubehaus.engine.imageUrl
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.Disposable
import coil3.request.ImageRequest
import kotlinx.coroutines.flow.distinctUntilChanged

/** the places in the list to have ready: [ahead] on both sides of the ones on the screen, the coming ones first */
internal fun aheadOf(first: Int, last: Int, size: Int, ahead: Int): List<Int> {
    if (ahead <= 0 || size <= 0 || last < first) return emptyList()
    return ((last + 1)..minOf(size - 1, last + ahead)).toList() + (maxOf(0, first - ahead) until minOf(first, size)).reversed()
}

/**
 * TubeHaus+ (Settings → Load ahead): the pictures of the next videos of a list are fetched and decoded before
 * they scroll in, so a fast scroll doesn't show grey boxes filling up. Only the pictures: composing coming items
 * ahead of time crashed (NoPrefetch.kt). [visible]: the keys of the list's items on the screen, [keyOf] an item's.
 */
@Composable
internal fun LoadAhead(app: AppState, items: List<Item>, keyOf: (Item) -> Any = { it.id }, visible: () -> List<Any>) {
    val set by app.store.settings.state.collectAsState()
    val ahead = if (app.platform.tv || app.platform.weak || set.hideThumbs) 0 else set.loadAhead
    val ctx = LocalPlatformContext.current
    LaunchedEffect(items, ahead) {
        if (ahead <= 0) return@LaunchedEffect
        val at = HashMap<Any, Int>(items.size * 2)
        items.forEachIndexed { i, it -> at[keyOf(it)] = i }
        val loader = SingletonImageLoader.get(ctx)
        val asked = HashMap<Int, List<Disposable>>()
        snapshotFlow { visible().mapNotNull { at[it] }.let { v -> if (v.isEmpty()) null else v.min() to v.max() } }
            .distinctUntilChanged()
            .collect { span ->
                val (first, last) = span ?: return@collect
                val want = aheadOf(first, last, items.size, ahead)
                // left far behind in a fast scroll: no longer worth its turn. On the screen now: left to finish
                val keep = want.toHashSet().apply { addAll(first..last) }
                asked.keys.filter { it !in keep }.forEach { i -> asked.remove(i)?.forEach { it.dispose() } }
                // a length that isn't known yet is asked for now too, not once its card is on the screen
                for (i in want) if (i !in asked) (items[i] as? Video)?.let { Lengths.want(it) }
                for (i in want) if (i !in asked) asked[i] = pictures(app, items[i]).map {
                    loader.enqueue(ImageRequest.Builder(ctx).data(imageUrl(it)).build())
                }
            }
    }
}

private fun pictures(app: AppState, i: Item): List<String> {
    if (i !is Video) return emptyList()
    val song = i.author.endsWith("- Topic") || i.author.endsWith("- 주제")
    val face = i.avatar.ifEmpty { app.store.lib.value.subs[i.channelId]?.thumb.orEmpty().ifEmpty { app.store.avatars.value[i.channelId].orEmpty() } }
    return listOf(if (song) "https://i.ytimg.com/vi/" + i.id + "/mqdefault.jpg" else i.thumb, face).filter { it.isNotEmpty() }
}
