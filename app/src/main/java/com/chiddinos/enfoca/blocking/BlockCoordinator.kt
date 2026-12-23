package com.chiddinos.enfoca.blocking

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.chiddinos.enfoca.core.time.TimeProvider
import com.chiddinos.enfoca.data.repository.BlockRepository
import com.chiddinos.enfoca.domain.BlockLookup
import com.chiddinos.enfoca.domain.SessionSchedule
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Mantiene coherente lo que NO es la decisión de bloqueo en sí:
 * el servicio en primer plano (mientras haya bloqueo o sesión activa) y la alarma del próximo cambio.
 *
 * El bloqueo real nunca depende de las alarmas: el servicio de accesibilidad compara la hora
 * actual con las sesiones en cada evento. Las alarmas solo sirven para la notificación.
 */
@Singleton
class BlockCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val blocks: BlockRepository,
    private val time: TimeProvider,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAsync() {
        scope.launch { refresh() }
    }

    suspend fun refresh() {
        val now = time.now()
        val zone = time.zone()
        val manual = blocks.observeBlocks().first()
        val sessions = blocks.observeSessions().first()

        if (BlockLookup.anyActive(manual, sessions, now, zone)) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, BlockService::class.java))
            } catch (e: Exception) {
                // Android puede negarlo desde segundo plano; el bloqueo sigue funcionando sin notificación.
                Log.w(TAG, "No se pudo iniciar el servicio en primer plano", e)
            }
        }
        scheduleNext(manual.filter { it.isActive(now) }.map { it.effectiveEnd }, sessions, now)
    }

    private fun scheduleNext(
        manualEnds: List<Long>,
        sessions: List<com.chiddinos.enfoca.domain.BlockSession>,
        now: Long,
    ) {
        val next = listOfNotNull(
            manualEnds.minOrNull(),
            SessionSchedule.nextBoundary(sessions, now, time.zone()),
        ).minOrNull()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, BlockAlarmReceiver::class.java).setAction(ACTION_ALARM),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (next == null) {
            alarmManager.cancel(pending)
        } else {
            // Inexacta a propósito: no necesita permiso de alarmas exactas y basta para la notificación.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next + 1_000, pending)
        }
    }

    companion object {
        const val ACTION_ALARM = "com.chiddinos.enfoca.action.BLOCK_ALARM"
        private const val TAG = "BlockCoordinator"
    }
}

/** Llega cuando empieza o termina una sesión/bloqueo (y tras reiniciar el teléfono). */
@AndroidEntryPoint
class BlockAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var coordinator: BlockCoordinator

    override fun onReceive(context: Context, intent: Intent) {
        coordinator.refreshAsync()
    }
}

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var coordinator: BlockCoordinator

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            coordinator.refreshAsync()
        }
    }
}
