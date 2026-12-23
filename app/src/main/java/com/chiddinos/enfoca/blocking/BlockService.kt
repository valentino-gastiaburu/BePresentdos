package com.chiddinos.enfoca.blocking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.chiddinos.enfoca.MainActivity
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.core.time.TimeProvider
import com.chiddinos.enfoca.data.repository.BlockRepository
import com.chiddinos.enfoca.domain.BlockLookup
import com.chiddinos.enfoca.domain.SessionSchedule
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Servicio en primer plano con una notificación discreta mientras hay un bloqueo o sesión activa. */
@AndroidEntryPoint
class BlockService : Service() {

    @Inject lateinit var blocks: BlockRepository
    @Inject lateinit var time: TimeProvider

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        // Notificación inicial inmediata: Android exige llamar a startForeground enseguida.
        startInForeground(buildNotification(until = null))
        if (loop?.isActive != true) {
            loop = scope.launch {
                while (true) {
                    val now = time.now()
                    val manual = blocks.observeBlocks().first()
                    val sessions = blocks.observeSessions().first()
                    if (!BlockLookup.anyActive(manual, sessions, now, time.zone())) {
                        stopSelf()
                        break
                    }
                    val until = (manual.filter { it.isActive(now) }.map { it.effectiveEnd } +
                        sessions.mapNotNull { SessionSchedule.activeWindow(it, now, time.zone())?.end }).maxOrNull()
                    val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, buildNotification(until))
                    delay(30_000)
                }
            }
        }
        return START_STICKY
    }

    private fun startInForeground(notification: Notification) {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
    }

    private fun buildNotification(until: Long?): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = if (until != null) {
            val hour = Instant.ofEpochMilli(until).atZone(time.zone()).format(DateTimeFormatter.ofPattern("HH:mm"))
            getString(R.string.notif_block_until, hour)
        } else {
            getString(R.string.notif_block_active)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notif_block_title))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL_ID = "block"
        const val NOTIFICATION_ID = 1
    }
}
