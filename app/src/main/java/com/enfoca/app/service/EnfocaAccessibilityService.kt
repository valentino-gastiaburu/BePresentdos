package com.enfoca.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Detecta la app en primer plano (TYPE_WINDOW_STATE_CHANGED).
 * En la Fase 1 solo existe para poder concederse desde Accesibilidad;
 * la lógica de intenciones y el overlay llegan en la Fase 2.
 */
class EnfocaAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Fase 2: delegar en el motor de intenciones.
    }

    override fun onInterrupt() = Unit
}
