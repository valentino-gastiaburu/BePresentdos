package com.chiddinos.enfoca.domain

/** Datos de un día ya terminado (o en curso) para evaluarlo. */
data class DayFacts(
    /** Alguna intención llegó a su límite diario. */
    val limitReached: Boolean,
    /** Se usó el modo de emergencia. */
    val emergencyUsed: Boolean,
    val blockedMs: Long,
)

data class DayResult(val fulfilled: Boolean, val xp: Int)

/**
 * Racha y experiencia. Un día se cumple si no alcanzaste ningún límite y no usaste emergencias.
 * XP: 20 por día cumplido + 1 por cada 5 min bloqueados (máx. 40).
 */
object Progress {
    const val FULFILLED_XP = 20
    const val MAX_BLOCK_XP = 40
    const val XP_PER_LEVEL = 100

    fun evaluate(facts: DayFacts): DayResult {
        val fulfilled = !facts.limitReached && !facts.emergencyUsed
        val blockXp = ((facts.blockedMs / 60_000) / 5).toInt().coerceAtMost(MAX_BLOCK_XP)
        return DayResult(fulfilled, (if (fulfilled) FULFILLED_XP else 0) + blockXp)
    }

    /**
     * Días seguidos cumplidos terminando en el último día de [results] (de más antiguo a más reciente).
     * El día en curso solo suma si ya está cumplido; si no, la racha llega hasta ayer.
     */
    fun streak(results: List<DayResult>, todayInProgress: Boolean = true): Int {
        val list = if (todayInProgress && results.isNotEmpty() && !results.last().fulfilled) {
            results.dropLast(1)
        } else {
            results
        }
        return list.takeLastWhile { it.fulfilled }.size
    }

    fun level(totalXp: Int): Int = 1 + totalXp / XP_PER_LEVEL
    fun xpIntoLevel(totalXp: Int): Int = totalXp % XP_PER_LEVEL
}
