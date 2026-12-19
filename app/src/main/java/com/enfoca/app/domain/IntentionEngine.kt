package com.enfoca.app.domain

/** Regla de una app: cuántas veces al día y cuántos minutos por apertura. */
data class Intention(
    val packageName: String,
    val maxOpensPerDay: Int = 10,
    val minutesPerOpen: Int = 5,
    val enabled: Boolean = true,
)

sealed interface Decision {
    /** Dejar pasar: sin regla, o dentro del tiempo ya permitido. */
    data object Allow : Decision

    /** Mostrar pausa con opción de abrir. [opensToday] son las aperturas ya consumidas. */
    data class Pause(val opensToday: Int, val max: Int, val minutes: Int) : Decision

    /** Límite diario alcanzado: bloquear sin opción de abrir. */
    data class LimitReached(val opensToday: Int, val max: Int) : Decision
}

/** Lógica pura (sin Android) para decidir qué hacer al abrir una app. */
class IntentionEngine {
    fun decide(
        intention: Intention?,
        opensToday: Int,
        allowedUntil: Long?,
        now: Long,
    ): Decision {
        if (intention == null || !intention.enabled) return Decision.Allow
        // Volver a la misma app dentro del tiempo permitido no cuenta como apertura nueva.
        if (allowedUntil != null && now < allowedUntil) return Decision.Allow
        if (opensToday >= intention.maxOpensPerDay) {
            return Decision.LimitReached(opensToday, intention.maxOpensPerDay)
        }
        return Decision.Pause(opensToday, intention.maxOpensPerDay, intention.minutesPerOpen)
    }
}
