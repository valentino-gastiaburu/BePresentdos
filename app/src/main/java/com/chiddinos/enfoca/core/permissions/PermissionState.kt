package com.chiddinos.enfoca.core.permissions

/** Estado de los permisos que Enfoca necesita. Lógica pura: fácil de probar. */
data class PermissionState(
    val accessibility: Boolean = false,
    val usageStats: Boolean = false,
    val overlay: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val notifications: Boolean = false,
) {
    /** Sin estos tres, el bloqueo no puede funcionar. */
    val requiredGranted: Boolean get() = accessibility && usageStats && overlay

    val grantedCount: Int
        get() = listOf(accessibility, usageStats, overlay, batteryOptimizationIgnored, notifications)
            .count { it }

    val total: Int get() = 5
}

/** Decide si nuestro servicio figura en el ajuste ENABLED_ACCESSIBILITY_SERVICES. */
object AccessibilityServiceMatcher {
    /**
     * [enabledServices] es la cadena "pkg/clase:pkg/clase" de Settings.Secure.
     * Las clases pueden venir abreviadas (".MiServicio") o completas.
     */
    fun isListed(enabledServices: String?, packageName: String, className: String): Boolean {
        if (enabledServices.isNullOrBlank()) return false
        return enabledServices.split(':').any { entry ->
            val parts = entry.trim().split('/')
            if (parts.size != 2) return@any false
            val pkg = parts[0]
            val cls = parts[1].let { if (it.startsWith(".")) pkg + it else it }
            pkg.equals(packageName, ignoreCase = true) && cls.equals(className, ignoreCase = true)
        }
    }
}
