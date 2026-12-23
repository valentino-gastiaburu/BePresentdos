package com.chiddinos.enfoca.domain

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocksTest {

    private val zone = ZoneId.of("America/Lima")
    private val min = 60_000L

    private fun block(start: Long, end: Long, endedAt: Long? = null, all: Boolean = true, pkgs: Set<String> = emptySet()) =
        ManualBlock(1, start, end, endedAt, all, pkgs)

    @Test
    fun `bloqueo manual esta activo hasta su fin o hasta que se corta`() {
        val b = block(0, 60 * min)
        assertTrue(b.isActive(30 * min))
        assertFalse(b.isActive(60 * min))
        assertFalse(b.copy(endedAt = 10 * min).isActive(30 * min))
    }

    @Test
    fun `todas las apps excluye esenciales y no lanzables`() {
        val b = block(0, 60 * min)
        assertTrue(BlockPolicy.isTargeted(b.allApps, b.packages, "com.instagram.android", launchable = true))
        assertFalse(BlockPolicy.isTargeted(b.allApps, b.packages, "com.android.settings", launchable = true))
        assertFalse(BlockPolicy.isTargeted(b.allApps, b.packages, "com.samsung.android.dialer", launchable = true))
        assertFalse(BlockPolicy.isTargeted(b.allApps, b.packages, "com.google.android.permissioncontroller", launchable = false))
    }

    @Test
    fun `seleccion concreta solo bloquea esas apps`() {
        val b = block(0, 60 * min, all = false, pkgs = setOf("com.instagram.android"))
        assertTrue(BlockPolicy.isTargeted(b.allApps, b.packages, "com.instagram.android", launchable = true))
        assertFalse(BlockPolicy.isTargeted(b.allApps, b.packages, "com.facebook.katana", launchable = true))
    }

    @Test
    fun `tiempo bloqueado no cuenta dos veces ventanas solapadas`() {
        val windows = listOf(TimeWindow(0, 30 * min), TimeWindow(20 * min, 50 * min), TimeWindow(70 * min, 80 * min))
        assertEquals(60 * min, BlockedTime.unionMs(windows, 0, 100 * min))
    }

    @Test
    fun `tiempo bloqueado se recorta al rango pedido`() {
        val windows = listOf(TimeWindow(0, 100 * min))
        assertEquals(20 * min, BlockedTime.unionMs(windows, 40 * min, 60 * min))
        assertEquals(0, BlockedTime.unionMs(windows, 200 * min, 300 * min))
    }

    @Test
    fun `blockUntil combina bloqueo manual y sesion`() {
        val now = 10 * 60 * min
        val manual = listOf(block(now - 10 * min, now + 30 * min))
        val none = BlockLookup.blockUntil(emptyList(), emptyList(), "a", true, now, zone)
        assertNull(none)
        assertEquals(now + 30 * min, BlockLookup.blockUntil(manual, emptyList(), "a", true, now, zone))
        assertNull(BlockLookup.blockUntil(manual, emptyList(), "com.android.settings", true, now, zone))
    }

    @Test
    fun `anyActive detecta bloqueo activo`() {
        val now = 100 * min
        assertTrue(BlockLookup.anyActive(listOf(block(0, 200 * min)), emptyList(), now, zone))
        assertFalse(BlockLookup.anyActive(listOf(block(0, 50 * min)), emptyList(), now, zone))
    }

    @Test
    fun `el motor bloquea sin opcion de abrir y respeta la emergencia`() {
        val engine = IntentionEngine()
        val now = 1_000L
        val blocked = AppStatus(null, 0, null, blockUntil = now + 10_000, emergencyUntil = null)
        assertEquals(Decision.Blocked(now + 10_000), engine.decide(blocked, now))
        // Una apertura de intención vigente NO salta el bloqueo
        assertEquals(Decision.Blocked(now + 10_000), engine.decide(blocked.copy(allowedUntil = now + 5_000), now))
        // La emergencia vigente sí deja pasar
        assertEquals(Decision.Allow, engine.decide(blocked.copy(emergencyUntil = now + 5_000), now))
        // Emergencia vencida vuelve a bloquear
        assertEquals(Decision.Blocked(now + 10_000), engine.decide(blocked.copy(emergencyUntil = now - 1), now))
        // Sin bloqueo vigente, manda la intención
        val intention = Intention("a", maxOpensPerDay = 2, minutesPerOpen = 5)
        val status = AppStatus(intention, 1, null, blockUntil = now - 1, emergencyUntil = null)
        assertEquals(Decision.Pause(1, 2, 5), engine.decide(status, now))
    }
}
