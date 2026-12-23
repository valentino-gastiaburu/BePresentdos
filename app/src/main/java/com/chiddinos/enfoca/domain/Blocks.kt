package com.chiddinos.enfoca.domain

/** Intervalo de bloqueo en milisegundos [start, end). */
data class TimeWindow(val start: Long, val end: Long)

/** Bloqueo manual iniciado con "Bloquear ahora". */
data class ManualBlock(
    val id: Long,
    val startedAt: Long,
    val endsAt: Long,
    val endedAt: Long?,
    val allApps: Boolean,
    val packages: Set<String>,
) {
    /** Cuándo terminó (o terminará) realmente: antes si se cortó por emergencia. */
    val effectiveEnd: Long get() = minOf(endsAt, endedAt ?: Long.MAX_VALUE)

    fun isActive(now: Long): Boolean = now in startedAt until effectiveEnd

    fun window() = TimeWindow(startedAt, effectiveEnd)
}

object BlockPolicy {
    /** Nunca se bloquean con "Todas las apps": llamadas, ajustes y emergencias. */
    val ESSENTIALS = setOf(
        "com.android.settings",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.android.incallui",
        "com.android.phone",
        "com.android.server.telecom",
        "com.samsung.android.app.telephonyui",
        "com.android.emergency",
        "com.samsung.android.emergencymode",
    )

    /**
     * ¿Aplica un bloqueo con ([allApps], [packages]) a [packageName]? [launchable] indica si es
     * una app con ícono de launcher (así "todas las apps" no toca diálogos ni servicios del sistema).
     */
    fun isTargeted(allApps: Boolean, packages: Set<String>, packageName: String, launchable: Boolean): Boolean {
        if (packageName in ESSENTIALS) return false
        return if (allApps) launchable else packageName in packages
    }
}

object BlockedTime {
    /** Un día cuenta como "cumplido" con al menos este tiempo de bloqueo completado. */
    const val FULFILLED_MS = 15 * 60_000L

    /** Milisegundos bloqueados dentro de [from, to], sin contar dos veces ventanas solapadas. */
    fun unionMs(windows: List<TimeWindow>, from: Long, to: Long): Long {
        if (to <= from) return 0
        val clipped = windows
            .map { maxOf(it.start, from) to minOf(it.end, to) }
            .filter { it.second > it.first }
            .sortedBy { it.first }
        var total = 0L
        var curStart = -1L
        var curEnd = -1L
        for ((s, e) in clipped) {
            if (curEnd < 0 || s > curEnd) {
                if (curEnd >= 0) total += curEnd - curStart
                curStart = s
                curEnd = e
            } else {
                curEnd = maxOf(curEnd, e)
            }
        }
        if (curEnd >= 0) total += curEnd - curStart
        return total
    }
}

object BlockLookup {
    /**
     * Hasta cuándo está bloqueada [packageName] ahora mismo por un bloqueo manual o una sesión.
     * Devuelve null si nada la bloquea.
     */
    fun blockUntil(
        blocks: List<ManualBlock>,
        sessions: List<BlockSession>,
        packageName: String,
        launchable: Boolean,
        now: Long,
        zone: java.time.ZoneId,
    ): Long? {
        val ends = mutableListOf<Long>()
        blocks.filter { it.isActive(now) && BlockPolicy.isTargeted(it.allApps, it.packages, packageName, launchable) }
            .forEach { ends += it.effectiveEnd }
        sessions.filter { it.enabled && BlockPolicy.isTargeted(it.allApps, it.packages, packageName, launchable) }
            .forEach { s -> SessionSchedule.activeWindow(s, now, zone)?.let { ends += it.end } }
        return ends.maxOrNull()
    }

    /** ¿Hay algún bloqueo o sesión activo (para mantener el servicio en primer plano)? */
    fun anyActive(blocks: List<ManualBlock>, sessions: List<BlockSession>, now: Long, zone: java.time.ZoneId): Boolean =
        blocks.any { it.isActive(now) } ||
            sessions.any { it.enabled && SessionSchedule.activeWindow(it, now, zone) != null }

    /** Todas las ventanas bloqueadas que tocan [from, to] (para "tiempo bloqueado" y la racha). */
    fun windows(
        blocks: List<ManualBlock>,
        sessions: List<BlockSession>,
        from: Long,
        to: Long,
        zone: java.time.ZoneId,
    ): List<TimeWindow> =
        blocks.map { it.window() } + sessions.flatMap { SessionSchedule.windows(it, from, to, zone) }
}
