package com.chiddinos.enfoca.data.apps

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(val packageName: String, val label: String)

@Singleton
class AppsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val pm get() = context.packageManager

    /** Apps con ícono de launcher (visibles gracias a <queries>), sin Enfoca. */
    suspend fun installedApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun label(packageName: String): String = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    /**
     * Apps más usadas en los últimos [days] días según UsageStatsManager.
     * Devuelve vacío si aún no se concedió el acceso a estadísticas.
     */
    suspend fun mostUsed(candidates: List<InstalledApp>, limit: Int = 8, days: Int = 7): List<InstalledApp> =
        withContext(Dispatchers.IO) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val stats = runCatching { usm.queryAndAggregateUsageStats(end - days * 86_400_000L, end) }
                .getOrNull().orEmpty()
            val homes = homePackages()
            val byPackage = candidates.associateBy { it.packageName }
            stats.values
                .filter { it.totalTimeInForeground > 60_000 && it.packageName !in homes }
                .sortedByDescending { it.totalTimeInForeground }
                .mapNotNull { byPackage[it.packageName] }
                .take(limit)
        }

    private fun homePackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }.toSet()
    }
}
