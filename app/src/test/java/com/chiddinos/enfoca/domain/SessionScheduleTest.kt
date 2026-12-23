package com.chiddinos.enfoca.domain

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionScheduleTest {

    private val zone = ZoneId.of("America/Lima")

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0) =
        LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()

    // 2026-12-21 es lunes
    private val night = BlockSession(
        name = "Modo nocturno",
        daysMask = BlockSession.maskOf(DayOfWeek.MONDAY),
        startMinute = 22 * 60,
        endMinute = 5 * 60,
        allApps = true,
    )

    private val morning = BlockSession(
        name = "Mañana enfocada",
        daysMask = BlockSession.ALL_DAYS,
        startMinute = 6 * 60,
        endMinute = 8 * 60 + 30,
        allApps = true,
    )

    @Test
    fun `sesion normal esta activa solo dentro de su horario`() {
        assertNull(SessionSchedule.activeWindow(morning, at(2026, 12, 21, 5, 59), zone))
        assertNotNull(SessionSchedule.activeWindow(morning, at(2026, 12, 21, 6, 0), zone))
        assertNotNull(SessionSchedule.activeWindow(morning, at(2026, 12, 21, 8, 29), zone))
        assertNull(SessionSchedule.activeWindow(morning, at(2026, 12, 21, 8, 30), zone))
    }

    @Test
    fun `sesion que cruza la medianoche esta activa antes y despues de las 00 00`() {
        assertTrue(night.crossesMidnight)
        assertNotNull(SessionSchedule.activeWindow(night, at(2026, 12, 21, 23, 30), zone)) // lunes noche
        assertNotNull(SessionSchedule.activeWindow(night, at(2026, 12, 22, 0, 30), zone)) // martes madrugada
        assertNotNull(SessionSchedule.activeWindow(night, at(2026, 12, 22, 4, 59), zone))
        assertNull(SessionSchedule.activeWindow(night, at(2026, 12, 22, 5, 0), zone))
    }

    @Test
    fun `la sesion nocturna del lunes no se activa la madrugada del lunes`() {
        // Pertenece al día en que EMPIEZA: la madrugada del lunes sería del domingo, que no está marcado.
        assertNull(SessionSchedule.activeWindow(night, at(2026, 12, 21, 2, 0), zone))
        assertNull(SessionSchedule.activeWindow(night, at(2026, 12, 21, 21, 59), zone))
    }

    @Test
    fun `la ventana nocturna termina a las 5 del dia siguiente`() {
        val w = SessionSchedule.activeWindow(night, at(2026, 12, 21, 23, 0), zone)!!
        assertEquals(at(2026, 12, 21, 22, 0), w.start)
        assertEquals(at(2026, 12, 22, 5, 0), w.end)
    }

    @Test
    fun `sesion deshabilitada nunca esta activa`() {
        assertNull(SessionSchedule.activeWindow(morning.copy(enabled = false), at(2026, 12, 21, 7, 0), zone))
    }

    @Test
    fun `proximo cambio es el inicio o el fin mas cercano`() {
        val now = at(2026, 12, 21, 7, 0) // dentro de la mañana
        assertEquals(at(2026, 12, 21, 8, 30), SessionSchedule.nextBoundary(listOf(morning), now, zone))
        val before = at(2026, 12, 21, 4, 0)
        assertEquals(at(2026, 12, 21, 6, 0), SessionSchedule.nextBoundary(listOf(morning), before, zone))
        assertNull(SessionSchedule.nextBoundary(emptyList(), now, zone))
    }

    @Test
    fun `las plantillas sugeridas tienen los horarios pedidos`() {
        assertEquals(6 * 60 to 8 * 60 + 30, SessionTemplate.MORNING.startMinute to SessionTemplate.MORNING.endMinute)
        assertEquals(22 * 60 to 5 * 60, SessionTemplate.NIGHT.startMinute to SessionTemplate.NIGHT.endMinute)
        assertEquals(9 * 60 + 30 to 17 * 60, SessionTemplate.DEEP_WORK.startMinute to SessionTemplate.DEEP_WORK.endMinute)
    }

    @Test
    fun `formato de hora`() {
        assertEquals("06:00", SessionSchedule.formatMinute(6 * 60))
        assertEquals("22:05", SessionSchedule.formatMinute(22 * 60 + 5))
        assertFalse(SessionSchedule.formatMinute(0).isEmpty())
    }
}
