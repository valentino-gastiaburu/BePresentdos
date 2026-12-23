package com.chiddinos.enfoca.ui.onboarding

import androidx.lifecycle.ViewModel
import com.chiddinos.enfoca.core.permissions.PermissionChecker
import com.chiddinos.enfoca.core.permissions.PermissionState
import com.chiddinos.enfoca.data.datastore.ConsentKind
import com.chiddinos.enfoca.data.datastore.Consents
import com.chiddinos.enfoca.data.datastore.SettingsRepository
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    private val checker: PermissionChecker,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(checker.current())
    val state: StateFlow<PermissionState> = _state.asStateFlow()

    val consents: StateFlow<Consents?> = settings.consents
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun accept(kind: ConsentKind) {
        viewModelScope.launch { settings.recordConsent(kind, System.currentTimeMillis()) }
    }

    /** Se llama al volver de Ajustes (ON_RESUME) para releer el estado real. */
    fun refresh() {
        _state.value = checker.current()
    }
}
