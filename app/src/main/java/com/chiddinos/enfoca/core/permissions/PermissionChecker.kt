package com.chiddinos.enfoca.core.permissions

import android.app.AppOpsManager
import android.content.Context
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.chiddinos.enfoca.service.EnfocaAccessibilityService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PermissionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun current(): PermissionState = PermissionState(
        accessibility = isAccessibilityEnabled(),
        usageStats = isUsageStatsGranted(),
        overlay = Settings.canDrawOverlays(context),
        batteryOptimizationIgnored = isBatteryOptimizationIgnored(),
        notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
    )

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        )
        return AccessibilityServiceMatcher.isListed(
            enabledServices = enabled,
            packageName = context.packageName,
            className = EnfocaAccessibilityService::class.java.name,
        )
    }

    private fun isUsageStatsGranted(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun isBatteryOptimizationIgnored(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}
