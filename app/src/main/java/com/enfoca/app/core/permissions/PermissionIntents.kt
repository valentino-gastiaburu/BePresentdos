package com.enfoca.app.core.permissions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Intents directos a cada ajuste. Se prueban en orden hasta que uno abre. */
object PermissionIntents {

    fun accessibility() = listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun usageStats(context: Context) = listOf(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, packageUri(context)),
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
    )

    fun overlay(context: Context) = listOf(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri(context)),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    )

    fun battery(context: Context) = listOf(
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context)),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    )

    fun notifications(context: Context) = listOf(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )

    /** Pantalla "Información de la app" (donde está "Permitir configuración restringida"). */
    fun appInfo(context: Context) = listOf(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context)),
    )

    private fun packageUri(context: Context) = Uri.parse("package:${context.packageName}")
}

/** Abre el primer intent que el sistema pueda resolver. Devuelve false si ninguno funcionó. */
fun Context.startFirstAvailable(intents: List<Intent>): Boolean {
    for (intent in intents) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: ActivityNotFoundException) {
            // probar el siguiente
        } catch (_: SecurityException) {
            // algunos OEM rechazan variantes del intent
        }
    }
    return false
}
