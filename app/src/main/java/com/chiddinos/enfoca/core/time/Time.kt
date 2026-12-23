package com.chiddinos.enfoca.core.time

import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Clave de día local ("2026-12-19"). Al cambiar de día cambia la clave: no hay nada que "reiniciar". */
object DayKeys {
    fun of(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toString()
}

/** Fuente de hora inyectable (los tests usan una fija). */
@Singleton
open class TimeProvider @Inject constructor() {
    open fun now(): Long = System.currentTimeMillis()
    open fun zone(): ZoneId = ZoneId.systemDefault()
    fun today(): String = DayKeys.of(now(), zone())
}
