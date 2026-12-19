package com.enfoca.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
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
import com.enfoca.app.overlay.iconBitmap
import com.enfoca.app.pause.PauseActivity
import com.enfoca.app.pause.PauseBridge
import com.enfoca.app.pause.PauseEvent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Detecta la app en primer plano y aplica las intenciones.
 *
 * La pausa se muestra como una Activity normal ([PauseActivity]). Si Android no deja abrirla
 * desde segundo plano (no confirma en [ACK_TIMEOUT_MS]), se usa el overlay como respaldo.
 */
@AndroidEntryPoint
class EnfocaAccessibilityService : AccessibilityService() {

    @Inject lateinit var intentionRepository: IntentionRepository
    @Inject lateinit var openRepository: OpenEventRepository
    @Inject lateinit var appsRepository: AppsRepository
    @Inject lateinit var time: TimeProvider
    @Inject lateinit var bridge: PauseBridge

    private val engine = IntentionEngine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var overlay: OverlayController

    private var intentions: Map<String, Intention> = emptyMap()

    /** Última app "real" en primer plano (o el launcher cuando el usuario salió). */
    private var currentPackage: String? = null

    /** App cuya pausa está en pantalla (Activity u overlay de respaldo). */
    private var pauseShownFor: String? = null
    private var activityAck = false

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
        scope.launch { bridge.events.collect(::onPauseEvent) }
        // Tras reiniciar el servicio, reprogramar la expulsión de aperturas aún vigentes.
        scope.launch {
            val active = withContext(Dispatchers.IO) { openRepository.activeAllowances() }
            active.forEach { scheduleExpiry(it.packageName, it.allowedUntil) }
        }
    }

    private fun onPauseEvent(event: PauseEvent) {
        when (event) {
            is PauseEvent.Shown -> if (event.packageName == pauseShownFor) activityAck = true
            is PauseEvent.Opened -> {
                pauseShownFor = null
                scheduleExpiry(event.packageName, event.allowedUntil)
            }
            is PauseEvent.Left -> {
                pauseShownFor = null
                suppressUntil[event.packageName] = time.now() + SUPPRESS_MS
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return // la propia app (pausa incluida)
        if (isTransient(pkg)) return // teclado, barra de sistema, diálogos del sistema

        currentPackage = pkg
        if (isLauncher(pkg)) {
            dismissPause() // el usuario salió
            return
        }

        val now = time.now()
        if ((suppressUntil[pkg] ?: 0L) > now) return
        if (pauseShownFor == pkg) return

        val intention = intentions[pkg]
        if (intention == null || !intention.enabled) {
            dismissPause()
            return
        }

        val token = ++eventSeq
        scope.launch {
            val (opens, allowedUntil) = withContext(Dispatchers.IO) {
                openRepository.countToday(pkg) to openRepository.latestAllowanceUntil(pkg)
            }
            if (token != eventSeq) return@launch
            when (val decision = engine.decide(intention, opens, allowedUntil, time.now())) {
                Decision.Allow -> dismissPause()
                is Decision.Pause -> showPause(pkg, decision)
                is Decision.LimitReached -> showLimit(pkg, decision)
            }
        }
    }

    // ---- Mostrar pausa (Activity con respaldo de overlay) ----

    private fun showPause(pkg: String, d: Decision.Pause) {
        launchPause(
            pkg,
            PauseActivity.intent(this, pkg, PauseActivity.MODE_PAUSE, d.opensToday, d.max, d.minutes),
            tracked = true,
            fallback = { showPauseOverlay(pkg, d) },
        )
    }

    private fun showLimit(pkg: String, d: Decision.LimitReached) {
        launchPause(
            pkg,
            PauseActivity.intent(this, pkg, PauseActivity.MODE_LIMIT, d.opensToday, d.max),
            tracked = true,
            fallback = { showLimitOverlay(pkg, d) },
        )
    }

    private fun launchPause(pkg: String, intent: Intent, tracked: Boolean, fallback: () -> Unit) {
        activityAck = false
        if (tracked) pauseShownFor = pkg
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo abrir la pausa como pantalla; uso overlay", e)
            fallback()
            return
        }
        // Android puede bloquear en silencio abrir una Activity desde segundo plano.
        handler.postDelayed({
            val stillNeeded = if (tracked) pauseShownFor == pkg else true
            if (!activityAck && stillNeeded) {
                Log.w(TAG, "La pausa no se mostró a tiempo; uso overlay")
                fallback()
            }
        }, ACK_TIMEOUT_MS)
    }

    private fun dismissPause() {
        if (pauseShownFor != null) {
            bridge.closeRequests.tryEmit(Unit)
            pauseShownFor = null
        }
        if (overlay.shownPackage != null) overlay.dismiss()
    }

    // ---- Respaldo: overlay ----

    private fun showPauseOverlay(pkg: String, d: Decision.Pause) {
        val content = PauseContent.Pause(
            appsRepository.label(pkg), packageManager.iconBitmap(pkg), d.opensToday, d.max, d.minutes,
        )
        overlay.show(pkg, onBack = { leaveFromOverlay(pkg) }) {
            PauseScreen(content, onBack = { leaveFromOverlay(pkg) }, onOpen = { openFromOverlay(pkg, d.minutes) })
        }
    }

    private fun showLimitOverlay(pkg: String, d: Decision.LimitReached) {
        val content = PauseContent.Limit(appsRepository.label(pkg), packageManager.iconBitmap(pkg), d.max)
        overlay.show(pkg, onBack = { leaveFromOverlay(pkg) }) {
            PauseScreen(content, onBack = { leaveFromOverlay(pkg) }, onOpen = {})
        }
    }

    private fun leaveFromOverlay(pkg: String) {
        pauseShownFor = null
        suppressUntil[pkg] = time.now() + SUPPRESS_MS
        performGlobalAction(GLOBAL_ACTION_HOME)
        handler.postDelayed({ overlay.dismiss() }, 250)
    }

    private fun openFromOverlay(pkg: String, minutes: Int) {
        scope.launch {
            val until = withContext(Dispatchers.IO) { openRepository.registerOpen(pkg, minutes) }
            pauseShownFor = null
            scheduleExpiry(pkg, until)
            overlay.dismiss()
        }
    }

    // ---- Fin del tiempo ----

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
        handler.postDelayed({
            launchPause(
                pkg,
                PauseActivity.intent(this, pkg, PauseActivity.MODE_TIME_UP),
                tracked = false,
                fallback = {
                    val content = PauseContent.TimeUp(appsRepository.label(pkg), packageManager.iconBitmap(pkg))
                    overlay.show(null, onBack = { overlay.dismiss() }, autoDismissAfterMs = TIME_UP_MS) {
                        PauseScreen(content, onBack = { overlay.dismiss() }, onOpen = {})
                    }
                },
            )
        }, 300)
    }

    // ---- Filtros ----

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
        const val TAG = "EnfocaService"
        const val SUPPRESS_MS = 2_000L
        const val TIME_UP_MS = 3_500L
        const val ACK_TIMEOUT_MS = 1_200L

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
