package com.enfoca.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.enfoca.app.core.time.TimeProvider
import com.enfoca.app.data.apps.AppsRepository
import com.enfoca.app.data.repository.IntentionRepository
import com.enfoca.app.data.repository.OpenEventRepository
import com.enfoca.app.domain.Decision
import com.enfoca.app.domain.Intention
import com.enfoca.app.domain.IntentionEngine
import com.enfoca.app.overlay.OverlayController
import com.enfoca.app.overlay.PauseContent
import com.enfoca.app.overlay.PauseScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Detecta la app en primer plano y aplica las intenciones:
 * pausa con opción de abrir, bloqueo por límite diario y expulsión al acabarse el tiempo.
 */
@AndroidEntryPoint
class EnfocaAccessibilityService : AccessibilityService() {

    @Inject lateinit var intentionRepository: IntentionRepository
    @Inject lateinit var openRepository: OpenEventRepository
    @Inject lateinit var appsRepository: AppsRepository
    @Inject lateinit var time: TimeProvider

    private val engine = IntentionEngine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var overlay: OverlayController

    private var intentions: Map<String, Intention> = emptyMap()

    /** Última app "real" en primer plano (o el launcher cuando el usuario salió). */
    private var currentPackage: String? = null

    /** Evita re-mostrar la pausa por eventos rezagados justo después de sacar al usuario. */
    private val suppressUntil = mutableMapOf<String, Long>()
    private val expiryTimers = mutableMapOf<String, Runnable>()

    /** Descarta decisiones asíncronas que quedaron viejas por un evento más reciente. */
    private var eventSeq = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlay = OverlayController(this)
        scope.launch {
            intentionRepository.observeAll().collect { list ->
                intentions = list.associateBy { it.packageName }
            }
        }
        // Tras reiniciar el servicio, reprogramar la expulsión de aperturas aún vigentes.
        scope.launch {
            val active = withContext(Dispatchers.IO) { openRepository.activeAllowances() }
            active.forEach { scheduleExpiry(it.packageName, it.allowedUntil) }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return // la propia app y su overlay
        if (isTransient(pkg)) return // teclado, barra de sistema, diálogos del sistema

        currentPackage = pkg
        if (isLauncher(pkg)) {
            overlay.dismiss() // el usuario salió
            return
        }

        val now = time.now()
        if ((suppressUntil[pkg] ?: 0L) > now) return
        if (overlay.isShowing && overlay.shownPackage == pkg) return

        val intention = intentions[pkg]
        if (intention == null || !intention.enabled) {
            overlay.dismiss()
            return
        }

        val token = ++eventSeq
        scope.launch {
            val (opens, allowedUntil) = withContext(Dispatchers.IO) {
                openRepository.countToday(pkg) to openRepository.latestAllowanceUntil(pkg)
            }
            if (token != eventSeq) return@launch
            when (val decision = engine.decide(intention, opens, allowedUntil, time.now())) {
                Decision.Allow -> overlay.dismiss()
                is Decision.Pause -> showPause(pkg, decision)
                is Decision.LimitReached -> showLimit(pkg, decision)
            }
        }
    }

    private fun showPause(pkg: String, decision: Decision.Pause) {
        val content = PauseContent.Pause(
            label = appsRepository.label(pkg),
            icon = iconOf(pkg),
            opensToday = decision.opensToday,
            max = decision.max,
            minutes = decision.minutes,
        )
        overlay.show(pkg, onBack = { leave(pkg) }) {
            PauseScreen(content, onBack = { leave(pkg) }, onOpen = { openApp(pkg, decision.minutes) })
        }
    }

    private fun showLimit(pkg: String, decision: Decision.LimitReached) {
        val content = PauseContent.Limit(appsRepository.label(pkg), iconOf(pkg), decision.max)
        overlay.show(pkg, onBack = { leave(pkg) }) {
            PauseScreen(content, onBack = { leave(pkg) }, onOpen = {})
        }
    }

    /** "Mejor no": volver al inicio del teléfono. */
    private fun leave(pkg: String) {
        suppressUntil[pkg] = time.now() + SUPPRESS_MS
        performGlobalAction(GLOBAL_ACTION_HOME)
        handler.postDelayed({ overlay.dismiss() }, 250)
    }

    /** "Abrir por N min": cuenta la apertura, deja pasar y programa la salida. */
    private fun openApp(pkg: String, minutes: Int) {
        scope.launch {
            val until = withContext(Dispatchers.IO) { openRepository.registerOpen(pkg, minutes) }
            scheduleExpiry(pkg, until)
            overlay.dismiss()
        }
    }

    private fun scheduleExpiry(pkg: String, until: Long) {
        expiryTimers.remove(pkg)?.let(handler::removeCallbacks)
        val task = Runnable {
            expiryTimers.remove(pkg)
            onTimeUp(pkg)
        }
        expiryTimers[pkg] = task
        handler.postDelayed(task, (until - time.now()).coerceAtLeast(0))
    }

    private fun onTimeUp(pkg: String) {
        if (currentPackage != pkg) return // ya salió por su cuenta
        suppressUntil[pkg] = time.now() + SUPPRESS_MS
        performGlobalAction(GLOBAL_ACTION_HOME)
        val content = PauseContent.TimeUp(appsRepository.label(pkg), iconOf(pkg))
        overlay.show(null, onBack = { overlay.dismiss() }, autoDismissAfterMs = TIME_UP_MS) {
            PauseScreen(content, onBack = { overlay.dismiss() }, onOpen = {})
        }
    }

    private fun iconOf(pkg: String): ImageBitmap? = runCatching {
        packageManager.getApplicationIcon(pkg).toBitmap(256, 256).asImageBitmap()
    }.getOrNull()

    private fun isLauncher(pkg: String): Boolean {
        val home = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            0,
        )?.activityInfo?.packageName
        return pkg == home || pkg in KNOWN_LAUNCHERS
    }

    /** Ventanas que no son "una app que el usuario abrió": no deben alterar el estado. */
    private fun isTransient(pkg: String): Boolean {
        if (pkg in SYSTEM_PACKAGES) return true
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.any { it.packageName == pkg }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        expiryTimers.values.forEach(handler::removeCallbacks)
        expiryTimers.clear()
        overlay.dismiss()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val SUPPRESS_MS = 2_000L
        const val TIME_UP_MS = 3_500L

        val SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "android",
            "com.samsung.android.app.cocktailbarservice", // panel lateral de Samsung
        )
        val KNOWN_LAUNCHERS = setOf(
            "com.sec.android.app.launcher",
            "com.google.android.apps.nexuslauncher",
            "com.android.launcher3",
        )
    }
}
