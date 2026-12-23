package com.chiddinos.enfoca.domain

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

    /** Bloqueo manual o sesión activa hasta [until]. Solo se puede abrir por emergencia. */
    data class Blocked(val until: Long) : Decision
}

/** Todo lo que se sabe de una app en este instante. */
data class AppStatus(
    val intention: Intention?,
    val opensToday: Int,
    /** Hasta cuándo está permitida por una apertura de intención. */
    val allowedUntil: Long?,
    /** Hasta cuándo la bloquea un bloqueo manual o sesión (null si ninguno la afecta). */
    val blockUntil: Long?,
    /** Hasta cuándo está abierta por una emergencia. */
    val emergencyUntil: Long?,
)

/** Lógica pura (sin Android) para decidir qué hacer al abrir una app. */
class IntentionEngine {

    fun decide(status: AppStatus, now: Long): Decision {
        if (status.blockUntil != null && now < status.blockUntil) {
            val inEmergency = status.emergencyUntil != null && now < status.emergencyUntil
            return if (inEmergency) Decision.Allow else Decision.Blocked(status.blockUntil)
        }
        return decide(status.intention, status.opensToday, status.allowedUntil, now)
    }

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
