package app.tubehaus.android

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * TubeHaus+ 日本語: a video's words, each marked ✗ (unknown), ~ (learning) or ✓ (known).
 * mode "quiz": after the video was watched (3 to 5 words; sending ends the quiz for that video);
 * mode "preview": before it, its most frequent unsure words, with a button to watch.
 * Plain views on purpose: nothing of the app's screens is touched.
 */
class NihongoActivity : Activity() {
    private val scope = MainScope()
    private val answers = LinkedHashMap<String, Pair<String, String>>()   // word -> (reading, state)

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra("id").orEmpty()
        val mode = intent.getStringExtra("mode") ?: "quiz"
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(28), dp(20), dp(20)) }
        val title = TextView(this).apply { textSize = 22f; setTypeface(typeface, Typeface.BOLD) }
        val sub = TextView(this).apply { textSize = 14f; alpha = 0.7f; setPadding(0, dp(4), 0, dp(12)) }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, dp(16), 0, 0) }
        col.addView(title); col.addView(sub); col.addView(list); col.addView(actions)
        setContentView(ScrollView(this).apply { addView(col) })
        title.text = if (mode == "quiz") "Tu as compris ces mots ?" else "Mots à voir avant"
        sub.text = "Chargement…"

        scope.launch {
            val info = Nihongo.get(this@NihongoActivity, if (mode == "quiz") "quiz/$id" else "video/$id")
            val words: JSONArray = info?.optJSONArray(if (mode == "quiz") "words" else "unknown_words") ?: JSONArray()
            if (info == null || words.length() == 0) { sub.text = "Rien à montrer pour cette vidéo."; return@launch }
            sub.text = if (mode == "quiz") "✗ inconnu · ~ en apprentissage · ✓ connu" else
                "${info.optString("title")}\n${if (info.has("classic") && !info.isNull("classic")) "${info.optDouble("classic").toInt()} % connus (${info.optDouble("estimate").toInt()})" else "${info.optDouble("coverage", 0.0).toInt()} % connus"} · ✗ inconnu · ~ en apprentissage · ✓ connu"
            for (i in 0 until minOf(words.length(), if (mode == "quiz") 5 else 15)) list.addView(row(words.getJSONObject(i)))
            if (mode == "quiz") {
                actions.addView(button("Passer") { send(id, "quiz", skip = true) })
                actions.addView(button("Envoyer") { send(id, "quiz", skip = false) })
            } else {
                actions.addView(button("Enregistrer") { b -> send(id, "preview", skip = false, then = false, btn = b) })
                actions.addView(button("Regarder") {
                    send(id, "preview", skip = false, then = false)
                    startActivity(Intent(this@NihongoActivity, MainActivity::class.java).apply {
                        action = Intent.ACTION_VIEW; data = Uri.parse("https://www.youtube.com/watch?v=$id")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    })
                    finish()
                })
            }
        }
    }

    private fun button(text: String, onClick: (Button) -> Unit): Button = Button(this).apply {
        this.text = text; isAllCaps = false; setOnClickListener { onClick(this) }
    }

    private fun row(w: JSONObject): View {
        val word = w.optString("word"); val reading = w.optString("reading")
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(8)) }
        // the word alone; its reading and its meaning only when asked (かな, sens)
        val meaning = w.optString("meaning")
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        left.addView(TextView(this).apply { this.text = word; textSize = 22f })
        val rd = TextView(this).apply { this.text = reading; textSize = 16f; alpha = 0.75f; visibility = View.GONE }
        val mn = TextView(this).apply { this.text = meaning; textSize = 14f; alpha = 0.75f; visibility = View.GONE }
        left.addView(rd); left.addView(mn)
        val reveal = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun small(label: String, target: TextView) = TextView(this).apply {
            this.text = label; textSize = 14f; setPadding(0, dp(4), dp(18), dp(4))
            setTextColor(0xFF2BB5A4.toInt())
            setOnClickListener {
                val show = target.visibility != View.VISIBLE
                target.visibility = if (show) View.VISIBLE else View.GONE
                this.alpha = if (show) 0.5f else 1f
            }
        }
        if (reading.isNotEmpty() && reading != word) reveal.addView(small("かな", rd))
        if (meaning.isNotEmpty()) reveal.addView(small("sens", mn))
        if (reveal.childCount > 0) left.addView(reveal)
        r.addView(left)
        val btns = listOf("unknown" to "✗", "learning" to "~", "known" to "✓").map { (state, label) ->
            Button(this).apply { this.text = label; tag = state; minWidth = dp(48); minimumWidth = dp(48) }
        }
        fun pick(state: String) {
            answers[word] = reading to state
            btns.forEach { it.alpha = if (it.tag == state) 1f else 0.35f; it.isSelected = it.tag == state }
        }
        btns.forEach { b -> b.setOnClickListener { pick(b.tag as String) }; r.addView(b) }
        when (w.optString("state")) { "learning" -> pick("learning"); "known" -> pick("known") }
        return r
    }

    private fun send(id: String, mode: String, skip: Boolean, then: Boolean = true, btn: Button? = null) {
        val arr = JSONArray()
        if (!skip) for ((word, v) in answers) arr.put(JSONObject().put("word", word).put("reading", v.first).put("state", v.second).put("known", v.second == "known"))
        if (btn != null && arr.length() == 0) { toast("Touche ✗, ~ ou ✓ sur au moins un mot"); return }
        val body = JSONObject().put("answers", arr).put("mode", mode).put("video", id)
        val ctx = applicationContext
        val was = btn?.text
        btn?.isEnabled = false; btn?.text = "…"
        val n = arr.length()
        // sent from a job of its own, not this screen's: the answers still go when the screen closes right away
        Nihongo.bg.launch {
            val ok = Nihongo.post(ctx, "calib", body)
            if (mode == "quiz") Nihongo.cancelQuiz(ctx)
            main.post {
                if (skip) return@post
                android.widget.Toast.makeText(ctx, if (ok) "✓ $n mot${if (n > 1) "s" else ""} enregistré${if (n > 1) "s" else ""}" else "Pas enregistré : pas de connexion au serveur", android.widget.Toast.LENGTH_SHORT).show()
                if (btn != null && !isDestroyed) {
                    btn.text = if (ok) "✓ Enregistré" else was
                    main.postDelayed({ if (!isDestroyed) { btn.text = was; btn.isEnabled = true } }, 1500)
                }
            }
        }
        if (then) finish()
    }

    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    private fun toast(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
