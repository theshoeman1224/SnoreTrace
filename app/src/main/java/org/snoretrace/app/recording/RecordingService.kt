package org.snoretrace.app.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import org.snoretrace.app.MainActivity
import org.snoretrace.app.R
import org.snoretrace.app.SnoreTrace
import org.snoretrace.app.domain.EndReason

class RecordingService : Service() {
    private val app get() = application as SnoreTrace
    private var activeId: String? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra("id")
        if (intent?.action == STOP) {
            if (id != null) app.stop(id)
            if (activeId == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        if (activeId != null) return START_NOT_STICKY
        val session = app.claim(id)
        if (session == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        try {
            startForeground(NOTIFICATION_ID, notification(session.id))
        } catch (_: RuntimeException) {
            app.startupFailed()
            stopSelf(startId)
            return START_NOT_STICKY
        }
        activeId = session.id
        app.record(session) {
            activeId = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        activeId?.let { app.stop(it, EndReason.ServiceLost) }
        super.onDestroy()
    }

    private fun notification(id: String): Notification {
        val stop = Intent(this, RecordingService::class.java)
            .setAction(STOP).setData("snoretrace:stop/$id".toUri()).putExtra("id", id)
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle(getString(R.string.notice_title))
            .setContentText(getString(R.string.notice_text))
            .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(Notification.Action.Builder(
                null, getString(R.string.stop),
                PendingIntent.getService(this, 0, stop, PendingIntent.FLAG_IMMUTABLE)
            ).build())
            .apply {
                if (Build.VERSION.SDK_INT >= 31) {
                    setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                }
            }.build()
    }

    companion object {
        const val NOTIFICATION_ID = 1
        private const val CHANNEL = "recording"
        private const val STOP = "org.snoretrace.app.STOP"

        fun canNotify(context: Context): Boolean {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.channel), NotificationManager.IMPORTANCE_LOW)
            )
            return notificationsEnabled(manager)
        }

        fun notificationsEnabled(manager: NotificationManager) =
            manager.areNotificationsEnabled() &&
                (manager.getNotificationChannel(CHANNEL)?.importance ?: 0) > NotificationManager.IMPORTANCE_NONE
    }
}
