package com.chiddinos.enfoca.ui.screentime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chiddinos.enfoca.core.permissions.PermissionChecker
import com.chiddinos.enfoca.core.time.TimeProvider
import com.chiddinos.enfoca.data.apps.AppsRepository
import com.chiddinos.enfoca.data.apps.InstalledApp
import com.chiddinos.enfoca.data.usage.UsageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Range { DAY, WEEK }

data class AppUsage(val app: InstalledApp, val ms: Long)
data class DayBar(val date: LocalDate, val ms: Long)

data class ScreenTimeState(
    val range: Range = Range.DAY,
    /** Días hacia atrás desde hoy (solo vista Día). */
    val dayOffset: Int = 0,
    val loading: Boolean = true,
    val hasAccess: Boolean = true,
    val date: LocalDate = LocalDate.now(),
    /** En vista Día es el total del día; en Semana, el promedio diario. */
    val totalMs: Long = 0,
    val apps: List<AppUsage> = emptyList(),
    val bars: List<DayBar> = emptyList(),
) {
    val canGoBack: Boolean get() = range == Range.DAY && dayOffset < MAX_DAYS_BACK
    val canGoForward: Boolean get() = range == Range.DAY && dayOffset > 0

    companion object {
        const val MAX_DAYS_BACK = 6
    }
}

@HiltViewModel
class ScreenTimeViewModel @Inject constructor(
    private val usage: UsageRepository,
    private val apps: AppsRepository,
    private val permissions: PermissionChecker,
    private val time: TimeProvider,
) : ViewModel() {

    private val _state = MutableStateFlow(ScreenTimeState())
    val state: StateFlow<ScreenTimeState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        refresh()
    }

    fun setRange(range: Range) {
        _state.update { it.copy(range = range, dayOffset = 0) }
        refresh()
    }

    fun shiftDay(delta: Int) {
        _state.update { it.copy(dayOffset = (it.dayOffset + delta).coerceIn(0, ScreenTimeState.MAX_DAYS_BACK)) }
        refresh()
    }

    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            val access = permissions.current().usageStats
            _state.update { it.copy(loading = true, hasAccess = access) }
            if (!access) {
                _state.update { it.copy(loading = false, apps = emptyList(), bars = emptyList(), totalMs = 0) }
                return@launch
            }
            val installed = apps.installedApps().associateBy { it.packageName }
            val zone = time.zone()
            val now = time.now()
            val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

            suspend fun usageOf(date: LocalDate): Map<String, Long> {
                val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
                val end = minOf(date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), now)
                if (end <= start) return emptyMap()
                return usage.usageBetween(start, end).filterKeys { it in installed }
            }

            val current = _state.value
            if (current.range == Range.DAY) {
                val date = today.minusDays(current.dayOffset.toLong())
                val perApp = usageOf(date)
                _state.update {
                    it.copy(
                        loading = false,
                        date = date,
                        totalMs = perApp.values.sum(),
                        apps = rank(perApp, installed),
                        bars = emptyList(),
                    )
                }
            } else {
                val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
                val perDay = days.map { it to usageOf(it) }
                val merged = mutableMapOf<String, Long>()
                perDay.forEach { (_, map) -> map.forEach { (pkg, ms) -> merged[pkg] = (merged[pkg] ?: 0L) + ms } }
                _state.update {
                    it.copy(
                        loading = false,
                        date = today,
                        totalMs = perDay.sumOf { (_, m) -> m.values.sum() } / days.size,
                        apps = rank(merged, installed),
                        bars = perDay.map { (d, m) -> DayBar(d, m.values.sum()) },
                    )
                }
            }
        }
    }

    private fun rank(perApp: Map<String, Long>, installed: Map<String, InstalledApp>): List<AppUsage> =
        perApp.entries
            .filter { it.value >= 1_000 }
            .sortedByDescending { it.value }
            .mapNotNull { (pkg, ms) -> installed[pkg]?.let { AppUsage(it, ms) } }
}
