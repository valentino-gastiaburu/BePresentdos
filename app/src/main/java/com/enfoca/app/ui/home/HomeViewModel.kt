package com.enfoca.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.enfoca.app.core.time.TimeProvider
import com.enfoca.app.data.apps.AppsRepository
import com.enfoca.app.data.repository.IntentionRepository
import com.enfoca.app.data.repository.OpenEventRepository
import com.enfoca.app.domain.Intention
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val intentions: IntentionRepository,
    opens: OpenEventRepository,
    private val apps: AppsRepository,
    private val time: TimeProvider,
) : ViewModel() {

    /** Emite la clave del día y la refresca: a medianoche los contadores vuelven a 0 solos. */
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

    fun save(intention: Intention) {
        viewModelScope.launch { intentions.save(intention) }
    }

    fun remove(packageName: String) {
        viewModelScope.launch { intentions.remove(packageName) }
    }
}
