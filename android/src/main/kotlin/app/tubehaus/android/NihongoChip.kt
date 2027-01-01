package app.tubehaus.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tubehaus.ui.WatchExtras
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * TubeHaus+ 日本語: "日本語 · 80 % (57) · mots" under the buttons of a video the mode has analysed; a tap opens its
 * words ([NihongoActivity], preview). Only on a device whose account has the mode (Nihongo.check wrote nihongo-on.txt);
 * nothing is asked for other accounts, and nothing shows for a video not analysed or not in Japanese.
 */
object NihongoChip {
    private val cache = ConcurrentHashMap<String, Pair<Long, String>>()   // video -> (when, label; "" = none)

    fun install(app: Context) {
        val ctx = app.applicationContext
        WatchExtras.slot = { id -> Chip(ctx, id) }
    }

    private fun label(o: JSONObject): String {
        val c = if (o.has("classic") && !o.isNull("classic")) "${o.optDouble("classic").toInt()} % (${o.optDouble("estimate").toInt()})"
            else "${o.optDouble("coverage", 0.0).toInt()} %"
        return "日本語 · $c · mots"
    }

    @Composable
    private fun Chip(ctx: Context, id: String) {
        val on = remember { File(ctx.filesDir, "nihongo-on.txt").exists() }
        if (!on) return
        var text by remember(id) { mutableStateOf(cache[id]?.second) }
        LaunchedEffect(id) {
            val c = cache[id]
            if (c != null && System.currentTimeMillis() - c.first < 10 * 60_000L) { text = c.second; return@LaunchedEffect }
            val o = Nihongo.get(ctx, "video/$id")
            val l = if (o != null && o.optString("id") == id && o.optString("subs") in setOf("auto", "manual")) label(o) else ""
            cache[id] = System.currentTimeMillis() to l
            text = l
        }
        val t = text
        if (t.isNullOrEmpty()) return
        AssistChip(
            onClick = {
                ctx.startActivity(Intent(ctx, NihongoActivity::class.java).setData(Uri.parse("tubehausplus:nihongo/preview/$id"))
                    .putExtra("id", id).putExtra("mode", "preview").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
            label = { Text(t) },
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
