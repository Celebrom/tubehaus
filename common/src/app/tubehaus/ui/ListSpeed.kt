package app.tubehaus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tubehaus.data.ListSpeeds

/** Celevision: the speed the videos of a playlist start at, in its header beside Play all; none: each video's usual one */
@Composable
internal fun ListSpeedButton(app: AppState, list: String) {
    if (!ListSpeeds.keeps(list)) return
    val s by app.store.settings.state.collectAsState()
    var menu by remember { mutableStateOf(false) }
    val now = listSpeed(s, list)
    Box {
        PillButton(now?.let(::speedText) ?: tr("Default speed"), Sym.Speed.outline, height = 36.dp) { menu = true }
        DropdownMenu(menu, { menu = false }) {
            for (x in listOf(null) + SPEEDS.filter { it in 0.5f..3f }) DropdownMenuItem(
                text = { Text(x?.let(::speedText) ?: tr("Use individual default video speed")) },
                leadingIcon = { if (x == now) Icon(Sym.Check.outline, null, Modifier.size(18.dp)) else Spacer(Modifier.size(18.dp)) },
                onClick = { menu = false; app.store.settings.update { ListSpeeds.with(it, list, x) } },
            )
        }
    }
}
