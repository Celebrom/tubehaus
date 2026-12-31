package app.tubehaus.rec

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Celevision: the subscriptions' videos that haven't started (a premiere, a planned stream) and those live now, as the
 * server's feed says. YouTube's RSS, which the feed comes from, lists them as plain uploads.
 */
object Upcoming {
    /** [starts]: video id -> when it starts, epoch seconds (0: YouTube doesn't say); [live]: the ids live now */
    data class States(val starts: Map<String, Long> = emptyMap(), val live: Set<String> = emptySet())

    private var now by mutableStateOf(States())

    fun learn(s: States) { if (s != now) now = s }
    /** when [id] starts, 0 when that isn't known; null when it isn't one still to come */
    fun startOf(id: String): Long? = now.starts[id]
    fun isLive(id: String): Boolean = id in now.live
}
