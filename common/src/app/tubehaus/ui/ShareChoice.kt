package app.tubehaus.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Celevision: something being shared that has two addresses, YouTube's and the server's */
class ShareAsk(val title: String, val youtube: String, val server: String)

/** the two addresses of [url] when it is a page of [server]; null for any other link, which is shared as it is */
internal fun shareAsk(title: String, url: String, server: String): ShareAsk? {
    val base = server.trim().trimEnd('/')
    if (!base.startsWith("http") || !url.startsWith("$base/")) return null
    val path = url.removePrefix(base)   // the server's pages have YouTube's own paths
    val video = Regex("/watch\\?v=([\\w-]+)").matchEntire(path)?.groupValues?.get(1)
    return ShareAsk(title, if (video != null) "https://youtu.be/$video" else "https://www.youtube.com$path", url)
}

/** Share, with a server connected: which of the two links to send */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShareChoice(app: AppState, ask: ShareAsk) {
    val c = MaterialTheme.colorScheme
    @Composable fun link(icon: ImageVector, label: String, url: String) = Row(
        Modifier.fillMaxWidth().clickable { app.shareAsk = null; app.sendLink(ask.title, url) }.padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 20.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(url, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Sheet(onDismissRequest = { app.shareAsk = null }, title = tr("Share"), containerColor = c.surfaceContainer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            link(Sym.PlayCircle.outline, tr("YouTube link"), ask.youtube)
            link(Sym.Home.outline, tr("Link to my server"), ask.server)
        }
    }
}
