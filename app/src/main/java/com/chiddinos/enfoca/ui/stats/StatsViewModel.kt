package com.chiddinos.enfoca.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chiddinos.enfoca.data.progress.DayEval
import com.chiddinos.enfoca.data.progress.ProgressRepository
import com.chiddinos.enfoca.data.progress.ProgressSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class StatsState(
    val summary: ProgressSummary? = null,
    /** Últimos 7 días, del más antiguo al de hoy. */
    val week: List<DayEval> = emptyList(),
) {
    val blockedMs: Long get() = week.sumOf { it.facts.blockedMs }
    val opens: Int get() = week.sumOf { it.opens }
    val emergencies: Int get() = week.sumOf { it.emergencies }
    val fulfilledDays: Int get() = week.count { it.result.fulfilled }
}

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val progress: ProgressRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(StatsState())
    val state: StateFlow<StatsState> = _state

    fun refresh() {
        viewModelScope.launch {
            val summary = progress.summary()
            _state.value = StatsState(summary, summary.days.takeLast(7))
        }
    }
}
