package com.chiddinos.enfoca.pause

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.chiddinos.enfoca.data.apps.AppsRepository
import com.chiddinos.enfoca.data.datastore.SettingsRepository
import com.chiddinos.enfoca.data.repository.OpenEventRepository
import com.chiddinos.enfoca.data.datastore.ThemeMode
import com.chiddinos.enfoca.overlay.EMERGENCY_MINUTES
import com.chiddinos.enfoca.overlay.PauseContent
import com.chiddinos.enfoca.overlay.PauseScreen
import com.chiddinos.enfoca.overlay.iconBitmap
import com.chiddinos.enfoca.ui.theme.EnfocaTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pantalla de pausa como una pantalla normal de Android: respeta la barra de navegación,
 * no desaparece al bajar las notificaciones y Atrás equivale a "Mejor no".
 * Se cierra sola cuando sale de pantalla de verdad (Home, recientes, pantalla apagada).
 */
@AndroidEntryPoint
class PauseActivity : ComponentActivity() {

    @Inject lateinit var bridge: PauseBridge
    @Inject lateinit var openRepository: OpenEventRepository
    @Inject lateinit var appsRepository: AppsRepository

    private var content by mutableStateOf<PauseContent?>(null)
    private var targetPackage: String = ""
    private var minutes: Int = 0
    private var finishing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleIntent(intent)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = leave()
            },
        )

        setContent {
            EnfocaTheme(mode = ThemeMode.DARK) {
                content?.let { PauseScreen(it, onBack = ::leave, onOpen = ::open) }
            }
        }
        bridge.events.tryEmit(PauseEvent.Shown(targetPackage))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
        bridge.events.tryEmit(PauseEvent.Shown(targetPackage))
    }

    /** Si la pausa deja de verse (Home, recientes, apagar pantalla) se cierra; al volver se reevalúa. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) closeScreen()
    }

    override fun onDestroy() {
        bridge.events.tryEmit(PauseEvent.Closed(targetPackage))
        super.onDestroy()
    }

    private fun closeScreen() {
        if (finishing) return
        finishing = true
        finishAndRemoveTask()
    }

    private fun handleIntent(intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_PACKAGE) ?: run { finish(); return }
        finishing = false
        targetPackage = pkg
        minutes = intent.getIntExtra(EXTRA_MINUTES, 5)
        val label = appsRepository.label(pkg)
        val icon = packageManager.iconBitmap(pkg)
        val max = intent.getIntExtra(EXTRA_MAX, 0)
        content = when (intent.getStringExtra(EXTRA_MODE)) {
            MODE_LIMIT -> PauseContent.Limit(label, icon, max)
            MODE_BLOCKED -> PauseContent.Blocked(label, icon, intent.getLongExtra(EXTRA_UNTIL, 0L))
            MODE_TIME_UP -> {
                lifecycleScope.launch {
                    delay(TIME_UP_MS)
                    closeScreen()
                }
                PauseContent.TimeUp(label, icon)
            }
            else -> PauseContent.Pause(label, icon, intent.getIntExtra(EXTRA_OPENS, 0), max, minutes)
        }
    }

    /** "Mejor no" / Atrás: ir al inicio del teléfono y cerrar la pausa. */
    private fun leave() {
        if (content is PauseContent.TimeUp) {
            closeScreen()
            return
        }
        bridge.events.tryEmit(PauseEvent.Left(targetPackage))
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        closeScreen()
    }

    /** "Abrir por N min" (o emergencia): registra y vuelve a la app que estaba debajo. */
    private fun open() {
        val pkg = targetPackage
        val mins = minutes
        val isEmergency = content is PauseContent.Blocked
        lifecycleScope.launch {
            val until = withContext(Dispatchers.IO) {
                if (isEmergency) openRepository.registerEmergency(pkg, EMERGENCY_MINUTES, "BLOQUEO")
                else openRepository.registerOpen(pkg, mins)
            }
            bridge.events.tryEmit(PauseEvent.Opened(pkg, until))
            closeScreen()
        }
    }

    companion object {
        const val MODE_PAUSE = "pause"
        const val MODE_LIMIT = "limit"
        const val MODE_BLOCKED = "blocked"
        const val MODE_TIME_UP = "time_up"

        private const val EXTRA_PACKAGE = "package"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_OPENS = "opens"
        private const val EXTRA_MAX = "max"
        private const val EXTRA_MINUTES = "minutes"
        private const val EXTRA_UNTIL = "until"
        private const val TIME_UP_MS = 3_500L

        fun intent(
            context: Context,
            packageName: String,
            mode: String,
            opens: Int = 0,
            max: Int = 0,
            minutes: Int = 0,
            until: Long = 0,
        ): Intent = Intent(context, PauseActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra(EXTRA_PACKAGE, packageName)
            .putExtra(EXTRA_MODE, mode)
            .putExtra(EXTRA_OPENS, opens)
            .putExtra(EXTRA_MAX, max)
            .putExtra(EXTRA_MINUTES, minutes)
            .putExtra(EXTRA_UNTIL, until)
    }
}
