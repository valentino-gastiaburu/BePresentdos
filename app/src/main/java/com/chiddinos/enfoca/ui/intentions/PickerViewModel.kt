package com.chiddinos.enfoca.ui.intentions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chiddinos.enfoca.data.apps.AppsRepository
import com.chiddinos.enfoca.data.apps.InstalledApp
import com.chiddinos.enfoca.data.repository.IntentionRepository
import com.chiddinos.enfoca.domain.Intention
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.Normalizer
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PickerState(
    val query: String = "",
    val loading: Boolean = true,
    val mostUsed: List<InstalledApp> = emptyList(),
    val apps: List<InstalledApp> = emptyList(),
    val configured: Set<String> = emptySet(),
)

@HiltViewModel
class PickerViewModel @Inject constructor(
    private val appsRepository: AppsRepository,
    private val intentions: IntentionRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val installed = MutableStateFlow<List<InstalledApp>?>(null)
    private val mostUsed = MutableStateFlow<List<InstalledApp>>(emptyList())

    val state: StateFlow<PickerState> = combine(
        query, installed, mostUsed, intentions.observeAll(),
    ) { q, apps, used, configured ->
        val all = apps.orEmpty()
        val filtered = if (q.isBlank()) all else all.filter { it.label.normalized().contains(q.normalized()) }
        PickerState(
            query = q,
            loading = apps == null,
            mostUsed = if (q.isBlank()) used else emptyList(),
            apps = filtered,
            configured = configured.map { it.packageName }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PickerState())

    init {
        viewModelScope.launch {
            val apps = appsRepository.installedApps()
            installed.value = apps
            mostUsed.value = appsRepository.mostUsed(apps)
        }
    }

    fun onQueryChange(value: String) = query.update { value }

    fun save(intention: Intention) {
        viewModelScope.launch { intentions.save(intention) }
    }

    private fun String.normalized(): String =
        Normalizer.normalize(this.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
}
