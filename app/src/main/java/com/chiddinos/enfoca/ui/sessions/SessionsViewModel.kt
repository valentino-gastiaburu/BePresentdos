package com.chiddinos.enfoca.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chiddinos.enfoca.blocking.BlockCoordinator
import com.chiddinos.enfoca.core.time.TimeProvider
import com.chiddinos.enfoca.data.apps.AppsRepository
import com.chiddinos.enfoca.data.apps.InstalledApp
import com.chiddinos.enfoca.data.datastore.SettingsRepository
import com.chiddinos.enfoca.data.repository.BlockRepository
import com.chiddinos.enfoca.domain.BlockSession
import com.chiddinos.enfoca.domain.SessionSchedule
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionRow(val session: BlockSession, val activeNow: Boolean)

@HiltViewModel
class SessionsViewModel @Inject constructor(
    private val blocks: BlockRepository,
    private val appsRepository: AppsRepository,
    private val settings: SettingsRepository,
    private val coordinator: BlockCoordinator,
    private val time: TimeProvider,
) : ViewModel() {

    private val ticker = flow {
        while (true) {
            emit(time.now())
            delay(15_000)
        }
    }

    val rows: StateFlow<List<SessionRow>> = combine(blocks.observeSessions(), ticker) { list, now ->
        list.map { SessionRow(it, it.enabled && SessionSchedule.activeWindow(it, now, time.zone()) != null) }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val apps: StateFlow<List<InstalledApp>> = _apps

    init {
        viewModelScope.launch { _apps.value = appsRepository.installedApps() }
    }

    fun save(session: BlockSession) {
        viewModelScope.launch {
            settings.ensureTrackingSince(time.today())
            blocks.saveSession(session)
            coordinator.refresh()
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            blocks.deleteSession(id)
            coordinator.refresh()
        }
    }

    fun setEnabled(session: BlockSession, enabled: Boolean) = save(session.copy(enabled = enabled))
}
