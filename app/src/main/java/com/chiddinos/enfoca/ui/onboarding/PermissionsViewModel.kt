package com.chiddinos.enfoca.ui.onboarding

import androidx.lifecycle.ViewModel
import com.chiddinos.enfoca.core.permissions.PermissionChecker
import com.chiddinos.enfoca.core.permissions.PermissionState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    private val checker: PermissionChecker,
) : ViewModel() {

    private val _state = MutableStateFlow(checker.current())
    val state: StateFlow<PermissionState> = _state.asStateFlow()

    /** Se llama al volver de Ajustes (ON_RESUME) para releer el estado real. */
    fun refresh() {
        _state.value = checker.current()
    }
}
