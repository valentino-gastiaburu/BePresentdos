package com.enfoca.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.enfoca.app.ui.AppRoot
import com.enfoca.app.ui.RootViewModel
import com.enfoca.app.ui.theme.EnfocaTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val rootViewModel: RootViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mode by rootViewModel.themeMode.collectAsStateWithLifecycle()
            EnfocaTheme(mode = mode) {
                AppRoot(rootViewModel)
            }
        }
    }
}
