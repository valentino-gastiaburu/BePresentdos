package com.chiddinos.enfoca.core.time

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DayKeysTest {

    private val lima = ZoneId.of("America/Lima")

    private fun millis(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0, zone: ZoneId = lima) =
        LocalDateTime.of(y, mo, d, h, mi, s).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `mismo dia comparte clave`() {
        assertEquals(
            DayKeys.of(millis(2026, 12, 19, 0, 0, 1), lima),
            DayKeys.of(millis(2026, 12, 19, 23, 59, 59), lima),
        )
    }

    @Test
    fun `a medianoche local cambia la clave y el contador vuelve a cero`() {
        val before = DayKeys.of(millis(2026, 12, 19, 23, 59, 59), lima)
        val after = DayKeys.of(millis(2026, 12, 20, 0, 0, 0), lima)
        assertEquals("2026-12-19", before)
        assertEquals("2026-12-20", after)
        assertNotEquals(before, after)
    }

    @Test
    fun `la medianoche se calcula en hora local y no en UTC`() {
        // 22:00 en Lima (UTC-5) ya es el día siguiente en UTC, pero sigue siendo el mismo día local.
        val key = DayKeys.of(millis(2026, 12, 19, 22, 0), lima)
        assertEquals("2026-12-19", key)
    }

    @Test
    fun `contar aperturas por clave de dia reinicia al cambiar de dia`() {
        // Simula open_event: (dayKey) de cada apertura.
        val opens = listOf(
            DayKeys.of(millis(2026, 12, 19, 10, 0), lima),
            DayKeys.of(millis(2026, 12, 19, 23, 58), lima),
            DayKeys.of(millis(2026, 12, 20, 0, 2), lima),
        )
        assertEquals(2, opens.count { it == "2026-12-19" })
        assertEquals(1, opens.count { it == "2026-12-20" })
    }
}
