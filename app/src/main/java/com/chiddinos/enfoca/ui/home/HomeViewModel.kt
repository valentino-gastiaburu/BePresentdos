package com.chiddinos.enfoca.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chiddinos.enfoca.blocking.BlockCoordinator
import com.chiddinos.enfoca.core.permissions.PermissionChecker
import com.chiddinos.enfoca.core.time.TimeProvider
import com.chiddinos.enfoca.data.apps.AppsRepository
import com.chiddinos.enfoca.data.apps.InstalledApp
import com.chiddinos.enfoca.data.datastore.BlockSelection
import com.chiddinos.enfoca.data.datastore.SettingsRepository
import com.chiddinos.enfoca.data.progress.ProgressRepository
import com.chiddinos.enfoca.data.progress.ProgressSummary
import com.chiddinos.enfoca.data.repository.BlockRepository
import com.chiddinos.enfoca.data.repository.IntentionRepository
import com.chiddinos.enfoca.data.repository.OpenEventRepository
import com.chiddinos.enfoca.data.usage.UsageRepository
import com.chiddinos.enfoca.domain.BlockLookup
import com.chiddinos.enfoca.domain.BlockedTime
import com.chiddinos.enfoca.domain.Intention
import com.chiddinos.enfoca.domain.ManualBlock
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IntentionRow(
    val intention: Intention,
    val label: String,
    val opensToday: Int,
)

data class WeekDay(
    val date: LocalDate,
    val isToday: Boolean,
    val fulfilled: Boolean,
    val future: Boolean,
)

data class YesterdayTop(val app: InstalledApp, val ms: Long)

/** Todo lo que depende del reloj: cronómetro, bloqueo activo y progreso. */
data class BlockUi(
    val now: Long = 0,
    val blockedTodayMs: Long = 0,
    val active: ManualBlock? = null,
    val selection: BlockSelection = BlockSelection(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val intentions: IntentionRepository,
    opens: OpenEventRepository,
    private val apps: AppsRepository,
    private val blockRepository: BlockRepository,
    private val settings: SettingsRepository,
    private val progressRepository: ProgressRepository,
    private val usage: UsageRepository,
    private val permissions: PermissionChecker,
    private val coordinator: BlockCoordinator,
    private val time: TimeProvider,
) : ViewModel() {

    private val dayKey = flow {
        while (true) {
            emit(time.today())
            delay(30_000)
        }
    }.distinctUntilChanged()

    val rows: StateFlow<List<IntentionRow>> = dayKey
        .flatMapLatest { key ->
            combine(intentions.observeAll(), opens.observeCounts(key)) { list, counts ->
                val byPackage = counts.associate { it.packageName to it.count }
                list.map { IntentionRow(it, apps.label(it.packageName), byPackage[it.packageName] ?: 0) }
                    .sortedBy { it.label.lowercase() }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val ticker = flow {
        while (true) {
            emit(time.now())
            delay(1_000)
        }
    }

    val blockUi: StateFlow<BlockUi> = combine(
        ticker,
        blockRepository.observeBlocks(),
        blockRepository.observeSessions(),
        settings.blockSelection,
    ) { now, blocks, sessions, selection ->
        val zone = time.zone()
        val dayStart = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val windows = BlockLookup.windows(blocks, sessions, dayStart, now, zone)
        BlockUi(
            now = now,
            blockedTodayMs = BlockedTime.unionMs(windows, dayStart, now),
            active = blocks.filter { it.isActive(now) }.maxByOrNull { it.effectiveEnd },
            selection = selection,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BlockUi())

    /** Se recalcula cuando cambian bloqueos, sesiones o aperturas de hoy. */
    val progress: StateFlow<ProgressSummary?> = combine(
        blockRepository.observeBlocks(),
        blockRepository.observeSessions(),
        rows,
    ) { _, _, _ -> progressRepository.summary() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val weekDays: StateFlow<List<WeekDay>> = combine(progress, dayKey) { summary, _ ->
        val today = LocalDate.now(time.zone())
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val byDate = summary?.days.orEmpty().associateBy { it.date }
        (0..6).map { i ->
            val date = monday.plusDays(i.toLong())
            WeekDay(
                date = date,
                isToday = date == today,
                fulfilled = date.isBefore(today) && byDate[date]?.result?.fulfilled == true,
                future = date.isAfter(today),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _installed = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installed

    private val _yesterday = MutableStateFlow<YesterdayTop?>(null)
    val yesterday: StateFlow<YesterdayTop?> = _yesterday

    init {
        viewModelScope.launch { _installed.value = apps.installedApps() }
        refreshYesterday()
    }

    fun refreshYesterday() {
        viewModelScope.launch {
            if (!permissions.current().usageStats) {
                _yesterday.value = null
                return@launch
            }
            val zone = time.zone()
            val day = LocalDate.now(zone).minusDays(1)
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val installed = apps.installedApps().associateBy { it.packageName }
            val top = usage.usageBetween(start, end)
                .filterKeys { it in installed }
                .maxByOrNull { it.value }
            _yesterday.value = top?.takeIf { it.value >= 60_000 }?.let { YesterdayTop(installed.getValue(it.key), it.value) }
        }
    }

    fun setSelection(allApps: Boolean, packages: Set<String>) {
        viewModelScope.launch {
            val current = settings.blockSelection.first()
            settings.setBlockSelection(current.copy(allApps = allApps, packages = packages))
        }
    }

    fun setMinutes(minutes: Int) {
        viewModelScope.launch {
            val current = settings.blockSelection.first()
            settings.setBlockSelection(current.copy(minutes = minutes))
        }
    }

    fun startBlock() {
        viewModelScope.launch {
            val selection = settings.blockSelection.first()
            if (blockRepository.activeBlocks().isNotEmpty()) return@launch
            if (!selection.allApps && selection.packages.isEmpty()) return@launch
            settings.ensureTrackingSince(time.today())
            blockRepository.startBlock(selection.allApps, selection.packages, selection.minutes)
            coordinator.refresh()
        }
    }

    /** Terminar antes de tiempo solo existe como emergencia: queda registrado. */
    fun endBlockByEmergency(id: Long) {
        viewModelScope.launch {
            blockRepository.endBlock(id)
            blockRepository.logEmergency(null, "TERMINAR_BLOQUEO")
            coordinator.refresh()
        }
    }

    fun saveIntention(intention: Intention) {
        viewModelScope.launch {
            settings.ensureTrackingSince(time.today())
            intentions.save(intention)
        }
    }

    fun removeIntention(packageName: String) {
        viewModelScope.launch { intentions.remove(packageName) }
    }
}
