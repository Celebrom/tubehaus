package app.tubehaus.android

import app.tubehaus.ui.Quiet
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import app.tubehaus.engine.Sys
import app.tubehaus.engine.Video
import app.tubehaus.ui.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * New video notifications on Android (Settings → New video notifications, on by default): about every
 * 15 minutes Android's own job scheduler wakes this, the subscriptions' feeds are read, and an upload not seen
 * before shows as a notification, while TubeHaus isn't on the screen (there the bell already counts it).
 * The same rules as the computer's (desktop/TrayMenu.kt): what was there the first time isn't news; Shorts,
 * channels without their bell on and uploads older than two days are left out. Each upload has its own notification.
 */
object UploadAlerts {
    private const val JOB_ID = 4711
    private const val CHANNEL = "uploads-each"
    internal const val NOTIFY_ID = 4712
    /** at most this many at once (the phone was off for a day) */
    private const val MOST = 10
    private const val EVERY_MS = 15 * 60_000L
    private const val MAX_AGE_SEC = 2 * 86400L
    /** besides what the feeds list now, this many uploads seen before are remembered, so each is told once */
    private const val KEEP = 600

    /** asked at each start; a job already there is left as it is */
    fun schedule(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        if (js.getPendingJob(JOB_ID) != null) return
        js.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(ctx, UploadAlertJob::class.java))
                .setPeriodic(EVERY_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build(),
        )
    }

    private fun seenFile(ctx: Context) = File(ctx.filesDir, "upload-alerts-seen.txt")

    /** one look at the feeds; false when it should be tried again later */
    suspend fun check(ctx: Context): Boolean {
        val state = ctx.tube.state
        seed(ctx)
        val set = state.store.settings.value
        if (!set.uploadAlerts || set.subsFeedOff || set.kids || state.store.lib.value.subs.isEmpty()) return true
        val all = runCatching { state.feed.all(force = true) }.getOrNull().orEmpty()
        if (all.isEmpty()) return false
        val file = seenFile(ctx)
        val first = !file.exists()
        val seen = if (first) emptyList() else file.readLines().filter { it.isNotBlank() }
        val (fresh, keep) = step(seen, all, set.bellOn.toSet(), Sys.nowMs() / 1000 - MAX_AGE_SEC)
        file.writeText(keep.joinToString("\n"))
        if (!first && fresh.isNotEmpty() && !onScreen()) notify(ctx, fresh)
        return true
    }

    /**
     * One look, without Android: the uploads to tell (not seen before, no Short, its bell on, newer than [from]) and
     * the uploads to remember for the next look. What the feeds list now goes last, so it is never the part let go
     * while it is still there: a stream live for days (whose time is when it was first seen, so it always looks
     * new) was among the first remembered and the first let go, and came back as news again and again.
     */
    internal fun step(seen: Collection<String>, all: List<Video>, bells: Set<String>, from: Long): Pair<List<Video>, List<String>> {
        val known = seen.toHashSet()
        val fresh = all.filter { it.id !in known && !it.short && it.channelId in bells && it.publishedAt > from }.distinctBy { it.id }
        val now = all.mapTo(LinkedHashSet()) { it.id }
        val keep = (seen.filter { it !in now } + now).takeLast(now.size + KEEP)
        return fresh to keep
    }

    /** TubeHaus is the app in front */
    private fun onScreen(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    /** one notification for each video, its picture in it and Watch later under it; Android stacks them as one group */
    private suspend fun notify(ctx: Context, fresh: List<Video>) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("New video notifications"), NotificationManager.IMPORTANCE_HIGH))
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val some = fresh.sortedByDescending { it.publishedAt }.take(MOST).reversed()
        for (v in some) {
            val open = Intent(ctx, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW; data = Uri.parse("https://www.youtube.com/watch?v=" + v.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            // its own address, so each notification keeps its own video
            val later = Intent(ctx, LaterReceiver::class.java).setData(Uri.parse("tubehausplus:later/" + v.id))
                .putExtra("id", v.id).putExtra("title", v.title).putExtra("author", v.author).putExtra("cid", v.channelId)
                .putExtra("len", v.lengthSec).putExtra("published", v.publishedAt).putExtra("views", v.views)
            val fixed = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pic = picture(v.thumb)
            nm.notify(v.id, NOTIFY_ID, NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(v.author.ifEmpty { "Celevision" })
                .setContentText(v.title)
                .setLargeIcon(pic)
                .setStyle(if (pic != null) NotificationCompat.BigPictureStyle().bigPicture(pic).bigLargeIcon(null as android.graphics.Bitmap?).setSummaryText(v.title)
                    else NotificationCompat.BigTextStyle().bigText(v.title))
                .setContentIntent(PendingIntent.getActivity(ctx, 0, open, fixed))
                .addAction(0, tr("Watch later"), PendingIntent.getBroadcast(ctx, 0, later, fixed))
                .setWhen(v.publishedAt * 1000).setShowWhen(true)
                .setGroup(CHANNEL)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build())
        }
        // what Android shows when it folds them together; silent, the videos have sounded
        nm.notify(NOTIFY_ID, NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr("New video notifications"))
            .setGroup(CHANNEL).setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setContentIntent(PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build())
    }

    /** the video's picture, without the black bars of its 4:3 thumbnail; null when it can't be had */
    private fun picture(url: String): android.graphics.Bitmap? = runCatching {
        app.tubehaus.engine.Net.client.newCall(okhttp3.Request.Builder().url(url).build()).execute().use { r ->
            val bytes = r.body?.bytes()?.takeIf { r.isSuccessful } ?: return null
            val b = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val h = b.width * 9 / 16
            if (h >= b.height) b else android.graphics.Bitmap.createBitmap(b, 0, (b.height - h) / 2, b.width, h)
        }
    }.getOrNull()

    /** the channels shipped with the app (assets/bells.txt) get their bell, once for each new list */
    fun seed(ctx: Context) {
        val store = ctx.tube.state.store
        val text = runCatching { ctx.assets.open("bells.txt").bufferedReader().readText() }.getOrNull() ?: return
        val ids = Regex("UC[\\w-]{22}").findAll(text).map { it.value }.toList()
        val key = ids.hashCode().toString()
        if (ids.isEmpty() || store.settings.value.bellSeed == key) return
        store.settings.update { it.copy(bellSeed = key, bellOn = (it.bellOn + ids).distinct()) }
    }
}

/** Watch later on a new video's notification: put in the list (and sent to the server), the app stays closed */
class LaterReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val id = i.getStringExtra("id") ?: return
        val v = Video(id, i.getStringExtra("title") ?: "", i.getStringExtra("author") ?: "", i.getStringExtra("cid") ?: "",
            i.getIntExtra("len", 0), views = i.getLongExtra("views", 0), publishedAt = i.getLongExtra("published", 0))
        val state = ctx.tube.state
        val done = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO + Quiet).launch {
            try {
                state.store.setInList("wl", v, true)
                state.store.lib.flushNow(); state.store.queue.flushNow()
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(ctx, tr("Watch later") + " \u2713", android.widget.Toast.LENGTH_SHORT).show()
                }
                ctx.getSystemService(NotificationManager::class.java)?.cancel(id, UploadAlerts.NOTIFY_ID)
                // no connection: it waits in the queue and goes with the next sync
                kotlinx.coroutines.withTimeoutOrNull(8000) { runCatching { state.sync.sync(pull = false) } }
            } finally { done.finish() }
        }
    }
}

/** Android's job scheduler runs this about every 15 minutes (UploadAlerts) */
class UploadAlertJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + Quiet)
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = scope.launch {
            runCatching { AccountAlerts.check(applicationContext) }
            runCatching { Nihongo.check(applicationContext) }   // TubeHaus+ 日本語 mode (Nihongo.kt); nothing for other accounts
            val ok = runCatching { UploadAlerts.check(applicationContext) }.getOrDefault(false)
            // smart downloads and the channels saved by themselves go on with the app closed (Discord): the job stays
            // until they are down, as long as Android lets it
            runCatching {
                val state = applicationContext.tube.state
                kotlinx.coroutines.withContext(Dispatchers.Main) { app.tubehaus.ui.saveInBackground(state) }
                val end = System.currentTimeMillis() + 8 * 60_000L
                kotlinx.coroutines.delay(3000)
                while (state.offline.pending.isNotEmpty() && System.currentTimeMillis() < end) kotlinx.coroutines.delay(3000)
            }
            jobFinished(params, !ok)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }
}
