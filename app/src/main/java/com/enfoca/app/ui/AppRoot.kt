package com.enfoca.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.enfoca.app.R
import com.enfoca.app.ui.navigation.MainScaffold
import com.enfoca.app.ui.onboarding.PermissionsScreen

/** Decide entre onboarding y la app principal según el ajuste guardado. */
@Composable
fun AppRoot(viewModel: RootViewModel = hiltViewModel()) {
    val onboardingDone by viewModel.onboardingDone.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (onboardingDone) {
            null -> Unit // leyendo ajustes: solo el fondo, sin parpadeo
            false -> PermissionsScreen(
                continueLabel = stringResource(R.string.perm_continue),
                onContinue = viewModel::completeOnboarding,
                modifier = Modifier.fillMaxSize(),
            )
            true -> MainScaffold()
        }
    }
}
