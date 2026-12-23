package com.chiddinos.enfoca.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {

    private val min = 60_000L

    private fun day(limit: Boolean = false, emergency: Boolean = false, blockedMin: Long = 0) =
        Progress.evaluate(DayFacts(limit, emergency, blockedMin * min))

    @Test
    fun `dia cumplido sin limite ni emergencia`() {
        assertTrue(day().fulfilled)
        assertFalse(day(limit = true).fulfilled)
        assertFalse(day(emergency = true).fulfilled)
    }

    @Test
    fun `xp suma dia cumplido y bloqueo con tope`() {
        assertEquals(20, day().xp)
        assertEquals(20 + 6, day(blockedMin = 30).xp) // 30 min / 5 = 6
        assertEquals(20 + 40, day(blockedMin = 24 * 60).xp) // tope de 40
        assertEquals(6, day(limit = true, blockedMin = 30).xp) // sin día cumplido solo el bloqueo
    }

    @Test
    fun `racha cuenta dias cumplidos seguidos hasta hoy`() {
        val ok = day()
        val bad = day(limit = true)
        assertEquals(3, Progress.streak(listOf(bad, ok, ok, ok)))
        assertEquals(0, Progress.streak(emptyList()))
    }

    @Test
    fun `hoy en curso no rompe la racha si aun no esta cumplido`() {
        val ok = day()
        val bad = day(limit = true)
        // hoy (último) está roto: la racha llega hasta ayer
        assertEquals(2, Progress.streak(listOf(ok, ok, bad), todayInProgress = true))
        // si hoy ya no está en curso, un día roto corta la racha
        assertEquals(0, Progress.streak(listOf(ok, ok, bad), todayInProgress = false))
    }

    @Test
    fun `nivel sube cada 100 xp`() {
        assertEquals(1, Progress.level(0))
        assertEquals(1, Progress.level(99))
        assertEquals(2, Progress.level(100))
        assertEquals(35, Progress.xpIntoLevel(235))
    }
}
