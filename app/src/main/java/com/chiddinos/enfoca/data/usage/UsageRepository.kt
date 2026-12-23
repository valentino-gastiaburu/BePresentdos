package com.chiddinos.enfoca.data.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.chiddinos.enfoca.domain.UsageAggregator
import com.chiddinos.enfoca.domain.UsageEventRaw
import com.chiddinos.enfoca.domain.UsageEventType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class UsageRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /** Milisegundos en primer plano por app entre [start] y [end]. Vacío si falta el permiso. */
    suspend fun usageBetween(start: Long, end: Long): Map<String, Long> = withContext(Dispatchers.IO) {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val raw = mutableListOf<UsageEventRaw>()
        try {
            val events = usm.queryEvents(start, end)
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                val type = when (e.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.RESUMED
                    UsageEvents.Event.ACTIVITY_PAUSED -> UsageEventType.PAUSED
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_SHOWN,
                    UsageEvents.Event.DEVICE_SHUTDOWN -> UsageEventType.STOP_ALL
                    else -> continue
                }
                raw += UsageEventRaw(e.timeStamp, e.packageName.orEmpty(), e.className.orEmpty(), type)
            }
        } catch (_: SecurityException) {
            return@withContext emptyMap()
        }
        UsageAggregator.aggregate(raw, start, end)
    }
}
