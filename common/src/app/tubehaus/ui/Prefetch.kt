@file:OptIn(ExperimentalFoundationApi::class)

package app.tubehaus.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.grid.LazyGridPrefetchStrategy

/**
 * Celevision: the next card of a list is composed between two frames, before it scrolls in, and not in the very
 * frame that shows it (a dropped frame at each new card). Only where [on]: the Android app, whose Compose is newer
 * than the one that crashed doing this (NoPrefetch.kt); the computer's app stays without.
 */
object Prefetch {
    @kotlin.concurrent.Volatile var on = false

    // one per list: a strategy remembers where its list is going
    fun list(): LazyListPrefetchStrategy = if (on) LazyListPrefetchStrategy() else NoListPrefetch
    fun grid(): LazyGridPrefetchStrategy = if (on) LazyGridPrefetchStrategy() else NoGridPrefetch
}

/**
 * Celevision: the AI-channel blocklist less the subscriptions, worked out once per change of either. Every card asks
 * for it, and the whole list (thousands of channels) was copied for each of them as soon as one subscription was on it.
 */
internal object SlopLessSubs {
    private class Kept(val block: Set<String>, val subs: Any, val left: Set<String>)
    @kotlin.concurrent.Volatile private var last: Kept? = null
    fun of(block: Set<String>, subs: Map<String, *>): Set<String> {
        last?.let { if (it.block === block && it.subs === subs) return it.left }
        val left = if (subs.keys.none { it in block }) block else block - subs.keys
        last = Kept(block, subs, left)
        return left
    }
}
