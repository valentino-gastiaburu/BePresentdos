package com.chiddinos.enfoca.domain

enum class UsageEventType { RESUMED, PAUSED, STOP_ALL }

data class UsageEventRaw(
    val time: Long,
    val packageName: String,
    val className: String,
    val type: UsageEventType,
)

/**
 * Convierte eventos de UsageStatsManager en milisegundos de primer plano por app.
 * Lógica pura (sin Android) para poder probarla.
 */
object UsageAggregator {

    fun aggregate(events: List<UsageEventRaw>, rangeStart: Long, rangeEnd: Long): Map<String, Long> {
        val totals = mutableMapOf<String, Long>()
        val open = mutableMapOf<Pair<String, String>, Long>() // (app, actividad) -> inicio
        val seen = mutableSetOf<Pair<String, String>>()

        fun add(pkg: String, from: Long, to: Long) {
            val ms = to.coerceIn(rangeStart, rangeEnd) - from.coerceIn(rangeStart, rangeEnd)
            if (ms > 0) totals[pkg] = (totals[pkg] ?: 0L) + ms
        }

        fun close(key: Pair<String, String>, at: Long) {
            val start = open.remove(key) ?: return
            add(key.first, start, at)
        }

        for (e in events.sortedBy { it.time }) {
            val key = e.packageName to e.className
            when (e.type) {
                UsageEventType.RESUMED -> if (key !in open) open[key] = e.time
                UsageEventType.PAUSED -> {
                    if (key in open) {
                        close(key, e.time)
                    } else if (key !in seen) {
                        // Ya estaba abierta al empezar el rango (p. ej. cruzó la medianoche).
                        add(e.packageName, rangeStart, e.time)
                    }
                }
                UsageEventType.STOP_ALL -> open.keys.toList().forEach { close(it, e.time) }
            }
            if (e.type != UsageEventType.STOP_ALL) seen += key
        }
        // Lo que sigue abierto al final del rango cuenta hasta el final.
        open.keys.toList().forEach { close(it, rangeEnd) }
        return totals
    }
}

/** Formatea milisegundos como "2 h 5 min", "35 min" o "<1 min". */
fun formatDuration(ms: Long): String {
    val totalMinutes = ms / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "$hours h $minutes min"
        hours > 0 -> "$hours h"
        totalMinutes > 0 -> "$minutes min"
        ms > 0 -> "<1 min"
        else -> "0 min"
    }
}

/** Cronómetro "HH:MM:SS". */
fun formatClock(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d:%02d".format(totalSeconds / 3600, totalSeconds % 3600 / 60, totalSeconds % 60)
}
