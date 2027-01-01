package app.tubehaus.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import app.tubehaus.engine.Net
import org.json.JSONObject
import java.io.File

/**
 * TubeHaus+: the 日本語 mode on the phone. Everything it knows comes from the nihongo container behind the same server
 * (/nihongo/api/...), asked with this device's own sign-in; the app itself keeps nothing of it but what it has already
 * told. An account the mode is not on for gets {"enabled": false} and then nothing happens (asked again 6 hours later).
 *
 * Asked with the new videos, about every 15 minutes (UploadAlertJob, one line there):
 *  - a suggestion, when the server says it is the moment ("Hey! J'ai trouvé ça, écoute ça"): at most once a day,
 *    at the hours the person usually watches, less often when they are ignored; a tap opens the video;
 *  - the quiz after a Japanese video watched through: 3 to 5 of its words, answered in [NihongoActivity].
 */
object Nihongo {
    private const val CHANNEL = "nihongo"
    private const val ID_SUGGEST = 4801
    private const val ID_QUIZ = 4802
    val bg = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    private fun endpoint(ctx: Context): Pair<String, Map<String, String>>? = ctx.tube.state.sync.endpoint()

    suspend fun get(ctx: Context, path: String): JSONObject? {
        val (base, h) = endpoint(ctx) ?: return null
        return runCatching { JSONObject(Net.get("$base/nihongo/api/$path", h)) }.getOrNull()
    }

    suspend fun post(ctx: Context, path: String, body: JSONObject): Boolean {
        val (base, h) = endpoint(ctx) ?: return false
        return runCatching { Net.post("$base/nihongo/api/$path", body.toString(), h) }.isSuccess
    }

    suspend fun check(ctx: Context) {
        val set = ctx.tube.state.store.settings.value
        if (set.kids) return
        val off = File(ctx.filesDir, "nihongo-off.txt")
        if (off.exists() && System.currentTimeMillis() - off.lastModified() < 6 * 3600_000L) return
        val me = get(ctx, "me") ?: return
        if (!me.optBoolean("enabled")) { off.writeText("off"); File(ctx.filesDir, "nihongo-on.txt").delete(); return }
        off.delete()
        File(ctx.filesDir, "nihongo-on.txt").writeText("on")
        shortcut(ctx)
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        quiz(ctx)
        suggest(ctx)
    }

    private fun channel(ctx: Context): NotificationManager? {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return null
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, "日本語", NotificationManager.IMPORTANCE_HIGH))
        return nm
    }

    private fun openVideo(ctx: Context, id: String, req: Int): PendingIntent {
        val open = Intent(ctx, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW; data = Uri.parse("https://www.youtube.com/watch?v=$id")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(ctx, req, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun words(ctx: Context, id: String, mode: String, req: Int): PendingIntent {
        val i = Intent(ctx, NihongoActivity::class.java).setData(Uri.parse("tubehausplus:nihongo/$mode/$id"))
            .putExtra("id", id).putExtra("mode", mode).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private suspend fun suggest(ctx: Context) {
        val s = get(ctx, "suggest") ?: return
        if (!s.optBoolean("due")) return
        val v = s.optJSONObject("video") ?: return
        val id = v.optString("id").takeIf { it.length == 11 } ?: return
        val nm = channel(ctx) ?: return
        val pct = if (!v.isNull("classic") && v.has("classic")) "${v.optDouble("classic").toInt()} % connus (${v.optDouble("estimate").toInt()})" else "${v.optDouble("coverage", 0.0).toInt()} % connus"
        val mins = (v.optInt("duration") + 59) / 60
        val line = listOfNotNull(pct, if (mins > 0) "$mins min" else null, v.optString("channel").ifEmpty { null }).joinToString(" · ")
        val pic = picture("https://i.ytimg.com/vi/$id/mqdefault.jpg")
        nm.notify(ID_SUGGEST, NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Hey! J'ai trouvé ça, écoute ça 🎧")
            .setContentText(v.optString("title"))
            .setSubText(line)
            .setLargeIcon(pic)
            .setStyle(if (pic != null) NotificationCompat.BigPictureStyle().bigPicture(pic).bigLargeIcon(null as android.graphics.Bitmap?).setSummaryText(v.optString("title"))
                else NotificationCompat.BigTextStyle().bigText(v.optString("title") + "\n" + line))
            .setContentIntent(openVideo(ctx, id, 40))
            .addAction(0, "Mots à voir avant", words(ctx, id, "preview", 41))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build())
    }

    private suspend fun quiz(ctx: Context) {
        val q = get(ctx, "quiz/pending")?.optJSONObject("quiz") ?: return
        val id = q.optString("id").takeIf { it.length == 11 } ?: return
        val told = File(ctx.filesDir, "nihongo-quiz-told.txt")
        val seen = if (told.exists()) told.readLines() else emptyList()
        if (id in seen) return
        told.writeText((seen + id).takeLast(200).joinToString("\n"))
        val n = q.optJSONArray("words")?.length() ?: 0
        val nm = channel(ctx) ?: return
        nm.notify(ID_QUIZ, NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Tu as compris ces mots ?")
            .setContentText("$n mots de « ${q.optString("title")} » · 10 secondes")
            .setContentIntent(words(ctx, id, "quiz", 42))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build())
    }

    /** long press on the app's icon → 日本語: the mode's page in the browser (stats, level, channels, Migaku) */
    private fun shortcut(ctx: Context) {
        if (Build.VERSION.SDK_INT < 25) return
        val base = endpoint(ctx)?.first ?: return
        val sm = ctx.getSystemService(android.content.pm.ShortcutManager::class.java) ?: return
        if (sm.dynamicShortcuts.any { it.id == "nihongo" }) return
        val page = Intent(Intent.ACTION_VIEW, Uri.parse("$base/nihongo/"))
        runCatching {
            sm.addDynamicShortcuts(listOf(android.content.pm.ShortcutInfo.Builder(ctx, "nihongo")
                .setShortLabel("日本語").setLongLabel("日本語 · mes progrès")
                .setIcon(android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_notification))
                .setIntent(page).build()))
        }
    }

    fun cancelQuiz(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java)?.cancel(ID_QUIZ)
    }

    private fun picture(url: String): android.graphics.Bitmap? = runCatching {
        Net.client.newCall(okhttp3.Request.Builder().url(url).build()).execute().use { r ->
            val bytes = r.body?.bytes()?.takeIf { r.isSuccessful } ?: return null
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }.getOrNull()
}
