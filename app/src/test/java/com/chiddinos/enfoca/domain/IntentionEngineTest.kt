package com.chiddinos.enfoca.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentionEngineTest {

    private val engine = IntentionEngine()
    private val intention = Intention("com.instagram.android", maxOpensPerDay = 3, minutesPerOpen = 5)
    private val now = 1_000_000L

    @Test
    fun `app sin intencion se deja pasar`() {
        assertEquals(Decision.Allow, engine.decide(null, 0, null, now))
    }

    @Test
    fun `intencion desactivada se deja pasar`() {
        assertEquals(Decision.Allow, engine.decide(intention.copy(enabled = false), 99, null, now))
    }

    @Test
    fun `bajo el limite muestra pausa con el conteo actual`() {
        val d = engine.decide(intention, opensToday = 2, allowedUntil = null, now = now)
        assertEquals(Decision.Pause(opensToday = 2, max = 3, minutes = 5), d)
    }

    @Test
    fun `al llegar al maximo bloquea sin opcion de abrir`() {
        val d = engine.decide(intention, opensToday = 3, allowedUntil = null, now = now)
        assertEquals(Decision.LimitReached(3, 3), d)
    }

    @Test
    fun `volver a la misma app dentro del tiempo permitido no es apertura nueva`() {
        val d = engine.decide(intention, opensToday = 1, allowedUntil = now + 60_000, now = now)
        assertEquals(Decision.Allow, d)
    }

    @Test
    fun `tiempo permitido vigente tiene prioridad sobre el limite diario`() {
        // Usó su última apertura: puede terminar el tiempo que ya tiene concedido.
        val d = engine.decide(intention, opensToday = 3, allowedUntil = now + 1, now = now)
        assertEquals(Decision.Allow, d)
    }

    @Test
    fun `tiempo permitido vencido vuelve a pedir pausa`() {
        val d = engine.decide(intention, opensToday = 1, allowedUntil = now, now = now)
        assertTrue(d is Decision.Pause)
        assertEquals(Decision.Pause(1, 3, 5), d)
    }

    @Test
    fun `tiempo vencido con limite alcanzado bloquea`() {
        val d = engine.decide(intention, opensToday = 3, allowedUntil = now - 1, now = now)
        assertTrue(d is Decision.LimitReached)
    }
}
