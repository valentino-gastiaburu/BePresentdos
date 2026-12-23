package com.chiddinos.enfoca.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.ui.navigation.MainScaffold
import com.chiddinos.enfoca.ui.onboarding.PermissionsScreen

/** Decide entre onboarding y la app principal según el ajuste guardado. */
@Composable
fun AppRoot(viewModel: RootViewModel) {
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
