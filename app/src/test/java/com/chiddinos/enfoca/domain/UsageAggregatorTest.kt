package com.chiddinos.enfoca.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageAggregatorTest {

    private val min = 60_000L
    private val start = 0L
    private val end = 600 * min

    private fun resume(t: Long, pkg: String, cls: String = "Main") = UsageEventRaw(t, pkg, cls, UsageEventType.RESUMED)
    private fun pause(t: Long, pkg: String, cls: String = "Main") = UsageEventRaw(t, pkg, cls, UsageEventType.PAUSED)
    private fun screenOff(t: Long) = UsageEventRaw(t, "", "", UsageEventType.STOP_ALL)

    @Test
    fun `suma sesiones separadas de la misma app`() {
        val r = UsageAggregator.aggregate(
            listOf(resume(10 * min, "a"), pause(20 * min, "a"), resume(30 * min, "a"), pause(35 * min, "a")),
            start, end,
        )
        assertEquals(15 * min, r["a"])
    }

    @Test
    fun `cambiar de actividad dentro de la misma app no duplica tiempo`() {
        val r = UsageAggregator.aggregate(
            listOf(
                resume(0, "a", "Home"), resume(5 * min, "a", "Detail"),
                pause(5 * min, "a", "Home"), pause(10 * min, "a", "Detail"),
            ),
            start, end,
        )
        assertEquals(10 * min, r["a"]) // Home 0-5 + Detail 5-10
    }

    @Test
    fun `apagar la pantalla cierra las sesiones abiertas`() {
        val r = UsageAggregator.aggregate(listOf(resume(10 * min, "a"), screenOff(25 * min)), start, end)
        assertEquals(15 * min, r["a"])
    }

    @Test
    fun `sesion que empezo antes del rango cuenta desde el inicio del rango`() {
        val r = UsageAggregator.aggregate(listOf(pause(8 * min, "a")), start, end)
        assertEquals(8 * min, r["a"])
    }

    @Test
    fun `sesion abierta al final cuenta hasta el final del rango`() {
        val r = UsageAggregator.aggregate(listOf(resume(590 * min, "a")), start, end)
        assertEquals(10 * min, r["a"])
    }

    @Test
    fun `formato de duracion`() {
        assertEquals("2 h 5 min", formatDuration(125 * min))
        assertEquals("1 h", formatDuration(60 * min))
        assertEquals("35 min", formatDuration(35 * min))
        assertEquals("<1 min", formatDuration(20_000))
        assertEquals("0 min", formatDuration(0))
    }
}
