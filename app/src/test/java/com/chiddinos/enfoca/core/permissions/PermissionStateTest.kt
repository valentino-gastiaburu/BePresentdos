package com.chiddinos.enfoca.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStateTest {

    private val pkg = "com.chiddinos.enfoca"
    private val cls = "com.chiddinos.enfoca.service.EnfocaAccessibilityService"

    @Test
    fun `requiredGranted exige accesibilidad, uso y overlay`() {
        assertFalse(PermissionState().requiredGranted)
        assertFalse(PermissionState(accessibility = true, usageStats = true).requiredGranted)
        assertTrue(PermissionState(accessibility = true, usageStats = true, overlay = true).requiredGranted)
    }

    @Test
    fun `bateria y notificaciones no bloquean el onboarding`() {
        val state = PermissionState(accessibility = true, usageStats = true, overlay = true)
        assertTrue(state.requiredGranted)
        assertEquals(3, state.grantedCount)
    }

    @Test
    fun `matcher reconoce clase completa`() {
        assertTrue(AccessibilityServiceMatcher.isListed("$pkg/$cls", pkg, cls))
    }

    @Test
    fun `matcher reconoce clase abreviada y varios servicios`() {
        val setting = "otra.app/otra.app.Svc:$pkg/.service.EnfocaAccessibilityService"
        assertTrue(AccessibilityServiceMatcher.isListed(setting, pkg, cls))
    }

    @Test
    fun `matcher rechaza vacio nulo y otros servicios`() {
        assertFalse(AccessibilityServiceMatcher.isListed(null, pkg, cls))
        assertFalse(AccessibilityServiceMatcher.isListed("", pkg, cls))
        assertFalse(AccessibilityServiceMatcher.isListed("otra.app/otra.app.Svc", pkg, cls))
        assertFalse(AccessibilityServiceMatcher.isListed("$pkg/otra.Clase", pkg, cls))
    }
}
