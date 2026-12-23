package com.chiddinos.enfoca.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.chiddinos.enfoca.core.time.TimeProvider
import com.chiddinos.enfoca.data.apps.AppsRepository
import com.chiddinos.enfoca.data.repository.BlockRepository
import com.chiddinos.enfoca.data.repository.IntentionRepository
import com.chiddinos.enfoca.data.repository.OpenEventRepository
import com.chiddinos.enfoca.domain.AppStatus
import com.chiddinos.enfoca.domain.BlockLookup
import com.chiddinos.enfoca.domain.BlockSession
import com.chiddinos.enfoca.domain.Decision
import com.chiddinos.enfoca.domain.ManualBlock
import com.chiddinos.enfoca.domain.Intention
import com.chiddinos.enfoca.domain.IntentionEngine
import com.chiddinos.enfoca.overlay.EMERGENCY_MINUTES
import com.chiddinos.enfoca.overlay.OverlayController
import com.chiddinos.enfoca.overlay.PauseContent
import com.chiddinos.enfoca.overlay.PauseScreen
import com.chiddinos.enfoca.overlay.iconBitmap
import com.chiddinos.enfoca.pause.PauseActivity
import com.chiddinos.enfoca.pause.PauseBridge
import com.chiddinos.enfoca.pause.PauseEvent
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
    @Inject lateinit var blockRepository: BlockRepository
    @Inject lateinit var appsRepository: AppsRepository
    @Inject lateinit var time: TimeProvider
    @Inject lateinit var bridge: PauseBridge
    @Inject lateinit var settings: com.chiddinos.enfoca.data.datastore.SettingsRepository

    /** Sin consentimiento aceptado, el servicio no hace nada aunque esté activado. */
    @Volatile private var consentGiven = false

    private val engine = IntentionEngine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var overlay: OverlayController

    private var intentions: Map<String, Intention> = emptyMap()
    private var blocks: List<ManualBlock> = emptyList()
    private var sessions: List<BlockSession> = emptyList()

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
        scope.launch { blockRepository.observeBlocks().collect { blocks = it } }
        scope.launch { blockRepository.observeSessions().collect { sessions = it } }
        scope.launch { bridge.events.collect(::onPauseEvent) }
        scope.launch { settings.consents.collect { consentGiven = it.accessibility } }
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
            is PauseEvent.Closed -> if (event.packageName == pauseShownFor) pauseShownFor = null
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!consentGiven) return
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

        evaluate(pkg)
    }

    /** Decide qué mostrar para [pkg] según intenciones, bloqueos y aperturas vigentes. */
    private fun evaluate(pkg: String) {
        val now = time.now()
        val intention = intentions[pkg]?.takeIf { it.enabled }
        val launchable = packageManager.getLaunchIntentForPackage(pkg) != null
        val blockUntil = BlockLookup.blockUntil(blocks, sessions, pkg, launchable, now, time.zone())
        if (intention == null && blockUntil == null) {
            dismissPause()
            return
        }

        val token = ++eventSeq
        scope.launch {
            val status = withContext(Dispatchers.IO) {
                AppStatus(
                    intention = intention,
                    opensToday = openRepository.countToday(pkg),
                    allowedUntil = openRepository.latestAllowanceUntil(pkg),
                    blockUntil = blockUntil,
                    emergencyUntil = openRepository.latestEmergencyUntil(pkg),
                )
            }
            if (token != eventSeq) return@launch
            when (val decision = engine.decide(status, time.now())) {
                Decision.Allow -> dismissPause()
                is Decision.Pause -> showPause(pkg, decision)
                is Decision.LimitReached -> showLimit(pkg, decision)
                is Decision.Blocked -> showBlocked(pkg, decision)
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

    private fun showBlocked(pkg: String, d: Decision.Blocked) {
        launchPause(
            pkg,
            PauseActivity.intent(this, pkg, PauseActivity.MODE_BLOCKED, until = d.until),
            tracked = true,
            fallback = { showBlockedOverlay(pkg, d) },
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

    /** Solo cierra el overlay de respaldo: la pantalla de pausa se cierra sola al salir de vista. */
    private fun dismissPause() {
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

    private fun showBlockedOverlay(pkg: String, d: Decision.Blocked) {
        val content = PauseContent.Blocked(appsRepository.label(pkg), packageManager.iconBitmap(pkg), d.until)
        overlay.show(pkg, onBack = { leaveFromOverlay(pkg) }) {
            PauseScreen(content, onBack = { leaveFromOverlay(pkg) }, onOpen = { emergencyFromOverlay(pkg) })
        }
    }

    private fun emergencyFromOverlay(pkg: String) {
        scope.launch {
            val until = withContext(Dispatchers.IO) {
                openRepository.registerEmergency(pkg, EMERGENCY_MINUTES, "BLOQUEO")
            }
            pauseShownFor = null
            scheduleExpiry(pkg, until)
            overlay.dismiss()
        }
    }

    private fun leaveFromOverlay(pkg: String) {
        pauseShownFor = null
        suppressUntil[pkg] = time.now() + SUPPRESS_MS
        goHome()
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

    /**
     * Terminó el tiempo de una apertura. No sacamos al usuario de la app: volvemos a evaluar
     * y mostramos nuestra pantalla encima (pausa, límite alcanzado o bloqueo). La salida
     * a Inicio solo ocurre si el usuario pulsa "Mejor no".
     */
    private fun onTimeUp(pkg: String) {
        if (currentPackage != pkg) return // ya salió por su cuenta
        handler.postDelayed({
            if (currentPackage == pkg && pauseShownFor != pkg) evaluate(pkg)
        }, 300)
    }

    /** Lleva al usuario al inicio. Solo se llama como respuesta a un toque suyo. */
    private fun goHome() {
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo ir al inicio", e)
        }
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
