package app.tubehaus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tubehaus.data.Settings
import kotlinx.coroutines.launch

/**
 * Nobody signed in, in a copy made for a household, and not answered yet. Not on a TV (nothing to type with), nor for a
 * child. A sign-in to that server that never worked (saved by +14 and before with a wrong password) counts as none.
 */
internal fun asksForAccount(app: AppState, s: Settings, problem: String?): Boolean {
    val server = app.platform.presetServer
    if (server.isEmpty() || s.accountAsked || s.kids || app.platform.tv) return false
    return s.server.isEmpty() || s.server == server && s.recAccount == null && problem == "login"
}

/** a name as the server keeps it: "Ariane " is "ariane" */
internal fun accountName(typed: String) = typed.trim().lowercase()

/** what is wrong with a new account before the server is asked, as its own answers are named; null when nothing is */
internal fun accountProblem(name: String, pass: String): String? = when {
    !Regex("[a-z0-9_]{3,24}").matches(name) -> "badName"
    pass.length < 8 -> "shortPassword"
    else -> null
}

/**
 * TubeHaus+: the first page of a copy made for a household ([Platform.presetServer]): make an account on its server,
 * sign in to one, or go on without. Settings → TubeHaus+ opens it again. The address and its key are filled in.
 */
@Composable
internal fun HouseAccount(app: AppState) {
    val server = app.platform.presetServer
    val key = app.platform.presetHeaders
    var mode by remember { mutableStateOf("") }          // "": the choice, "new": an account to make, "in": one to sign in to
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var seen by remember { mutableStateOf(false) }
    var invite by remember { mutableStateOf("") }
    var wantsInvite by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { wantsInvite = app.sync.wantsInvite(server, key) }

    fun go() {
        val name = accountName(user)
        error = if (mode == "new") accountProblem(name, pass) else null
        if (error != null || busy) return
        busy = true
        app.scope.launch {
            try {
                if (mode == "new") {
                    val e = app.sync.signUp(server, name, pass, invite, key)
                    if (e == "needsInvite") wantsInvite = true
                    if (e != null) { error = e; return@launch }
                    mode = "in"          // it is made: should signing in fail now, only that is tried again
                }
                // videos come straight from YouTube, not through the household's connection, until the switch says otherwise
                app.store.settings.update { it.copy(serverPlayback = false) }
                val e = app.sync.connect(server, name, pass, key)
                if (e != null) { error = e; return@launch }
                app.store.settings.update { it.copy(accountAsked = true) }
                app.toast(tr("Connected: the library is shared with the server"))
            } finally { busy = false }
        }
    }

    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Logo(Modifier.padding(bottom = 24.dp))
            if (mode.isEmpty()) {
                Text(tr("Your account"), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(tr("With an account, your subscriptions, history and playlists are kept on the server and are the same on all your devices."),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
                Button(onClick = { mode = "new" }, modifier = Modifier.fillMaxWidth()) { Text(tr("Create an account")) }
                OutlinedButton(onClick = { mode = "in" }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(tr("I already have an account")) }
                TextButton(onClick = {
                    if (app.store.settings.value.server.isNotEmpty()) app.sync.disconnect()       // the sign-in that never worked
                    app.store.settings.update { it.copy(accountAsked = true) }
                }, modifier = Modifier.padding(top = 12.dp)) {
                    Text(tr("Continue without an account"))
                }
                return@Column
            }
            val new = mode == "new"
            Text(tr(if (new) "Create an account" else "Sign in"), style = MaterialTheme.typography.headlineSmall)
            Text(server.substringAfter("://"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 16.dp))
            OutlinedTextField(user, { user = it; error = null }, Modifier.fillMaxWidth(), singleLine = true, enabled = !busy, label = { Text(tr("User name")) },
                supportingText = if (new) ({ Text(tr("3 to 24 letters without accents, numbers or _")) }) else null,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next))
            OutlinedTextField(pass, { pass = it; error = null }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, enabled = !busy, label = { Text(tr("Password")) },
                supportingText = if (new) ({ Text(tr("At least 8 characters")) }) else null,
                visualTransformation = if (seen) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { TextButton(onClick = { seen = !seen }) { Text(tr(if (seen) "Hide" else "Show")) } },
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))
            if (new && wantsInvite) OutlinedTextField(invite, { invite = it; error = null }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, enabled = !busy,
                label = { Text(tr("Invite code")) }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done))
            error?.let { Text(serverProblem(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) }
            Button(onClick = { go() }, enabled = !busy && user.isNotBlank() && pass.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                Text(tr(if (busy) "Connecting…" else if (new) "Create an account" else "Sign in"))
            }
            TextButton(onClick = { mode = if (new) "in" else "new"; error = null }, enabled = !busy, modifier = Modifier.padding(top = 8.dp)) {
                Text(tr(if (new) "I already have an account" else "Create an account"))
            }
            TextButton(onClick = { mode = ""; error = null }, enabled = !busy) { Text(tr("Back")) }
        }
    }
}
