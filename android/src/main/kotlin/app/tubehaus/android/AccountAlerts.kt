package app.tubehaus.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import app.tubehaus.data.ServerAccount
import app.tubehaus.data.ServerSync
import app.tubehaus.ui.tr
import java.io.File

/**
 * TubeHaus+: tells the server's owner that someone made an account on it. Asked with the new videos, about every
 * 15 minutes (UploadAlertJob); the server gives its accounts to its owner alone, so nobody else is ever told.
 * The accounts there at the first look aren't news. A tap opens the server's page where accounts are managed.
 */
object AccountAlerts {
    private const val CHANNEL = "accounts"
    private const val NOTIFY_ID = 4713

    suspend fun check(ctx: Context) {
        val state = ctx.tube.state
        val set = state.store.settings.value
        if (!set.accountAlerts || set.kids) return
        val base = ServerSync.normalize(set.server) ?: return
        val all = state.sync.accounts() ?: return
        val file = File(ctx.filesDir, "account-alerts-seen.txt")
        val (fresh, keep) = step(if (file.exists()) file.readLines() else null, base, all)
        if (fresh.isNotEmpty() && !notify(ctx, fresh, state.platform.presetServer.ifEmpty { base })) return
        file.writeText(keep.joinToString("\n"))
    }

    /**
     * One look, without Android: the accounts to tell and the lines to remember (the server, then each account with when
     * it was made: a name deleted and taken again is news). A first look, or another server, only learns who is there.
     */
    internal fun step(seen: List<String>?, base: String, all: List<ServerAccount>): Pair<List<ServerAccount>, List<String>> {
        fun key(a: ServerAccount) = a.name + " " + a.created
        val known = seen?.takeIf { it.firstOrNull() == base }?.toHashSet()
        return (if (known == null) emptyList() else all.filter { !it.owner && key(it) !in known }) to listOf(base) + all.map(::key)
    }

    /** false when Android doesn't let it show: told at a later look instead */
    private fun notify(ctx: Context, fresh: List<ServerAccount>, base: String): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return false
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("New account notifications"), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(ctx, 2, Intent(Intent.ACTION_VIEW, Uri.parse("$base/y/server.html?users=1")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        for (a in fresh) nm.notify(a.name, NOTIFY_ID, NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr("New account on your server"))
            .setContentText(a.name)
            .setContentIntent(open)
            .addAction(0, tr("Manage accounts"), open)
            .apply { if (a.created > 0) setWhen(a.created * 1000).setShowWhen(true) }
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build())
        return true
    }
}
