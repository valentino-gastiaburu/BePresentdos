package com.chiddinos.enfoca.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/** Sesión programada recurrente. [daysMask]: bit0 = lunes ... bit6 = domingo. */
data class BlockSession(
    val id: Long = 0,
    val name: String,
    val daysMask: Int,
    val startMinute: Int,
    val endMinute: Int,
    val enabled: Boolean = true,
    val allApps: Boolean = false,
    val packages: Set<String> = emptySet(),
) {
    fun runsOn(day: DayOfWeek): Boolean = daysMask and (1 shl (day.value - 1)) != 0

    /** Termina al día siguiente (p. ej. 22:00-05:00). */
    val crossesMidnight: Boolean get() = endMinute <= startMinute

    companion object {
        const val ALL_DAYS = 0b1111111
        const val MINUTES_PER_DAY = 24 * 60

        fun maskOf(vararg days: DayOfWeek): Int = days.fold(0) { acc, d -> acc or (1 shl (d.value - 1)) }
    }
}

/** Plantillas sugeridas. */
enum class SessionTemplate(val nameEs: String, val startMinute: Int, val endMinute: Int) {
    MORNING("Mañana enfocada", 6 * 60, 8 * 60 + 30),
    NIGHT("Modo nocturno", 22 * 60, 5 * 60),
    DEEP_WORK("Enfoque total", 9 * 60 + 30, 17 * 60),
}

object SessionSchedule {

    /**
     * Ventanas de la sesión que tocan el rango [from, to]. Una sesión que cruza la medianoche
     * pertenece al día en que EMPIEZA (la de lunes 22:00-05:00 termina el martes a las 05:00).
     */
    fun windows(session: BlockSession, from: Long, to: Long, zone: ZoneId): List<TimeWindow> {
        if (!session.enabled) return emptyList()
        val result = mutableListOf<TimeWindow>()
        val firstDay = java.time.Instant.ofEpochMilli(from).atZone(zone).toLocalDate().minusDays(1)
        val lastDay = java.time.Instant.ofEpochMilli(to).atZone(zone).toLocalDate()
        var day = firstDay
        while (!day.isAfter(lastDay)) {
            if (session.runsOn(day.dayOfWeek)) {
                val start = instant(day, session.startMinute, zone)
                val endDay = if (session.crossesMidnight) day.plusDays(1) else day
                val end = instant(endDay, session.endMinute, zone)
                if (end > from && start < to) result += TimeWindow(start, end)
            }
            day = day.plusDays(1)
        }
        return result
    }

    /** Si la sesión está activa en [now], devuelve su ventana actual. */
    fun activeWindow(session: BlockSession, now: Long, zone: ZoneId): TimeWindow? =
        windows(session, now, now + 1, zone).firstOrNull { now >= it.start && now < it.end }

    /** Próximo cambio (inicio o fin) de cualquier sesión después de [now]; null si no hay ninguna. */
    fun nextBoundary(sessions: List<BlockSession>, now: Long, zone: ZoneId): Long? =
        sessions.filter { it.enabled }
            .flatMap { windows(it, now, now + 8L * 24 * 3_600_000, zone) }
            .flatMap { listOf(it.start, it.end) }
            .filter { it > now }
            .minOrNull()

    private fun instant(day: LocalDate, minuteOfDay: Int, zone: ZoneId): Long =
        day.atStartOfDay(zone).plusMinutes(minuteOfDay.toLong()).toInstant().toEpochMilli()

    fun formatMinute(minute: Int): String = "%02d:%02d".format(minute / 60 % 24, minute % 60)
}
