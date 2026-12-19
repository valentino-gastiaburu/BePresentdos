package com.enfoca.app.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.enfoca.app.ui.theme.EnfocaTheme

/** Muestra una pantalla Compose a pantalla completa por encima de cualquier app. */
class OverlayController(private val service: AccessibilityService) {

    private val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var root: OverlayRoot? = null
    private var owner: OverlayLifecycleOwner? = null
    private var autoDismiss: Runnable? = null

    /** Paquete al que pertenece el overlay visible (null si no hay o es un aviso genérico). */
    var shownPackage: String? = null
        private set

    val isShowing: Boolean get() = root != null

    fun show(
        packageName: String?,
        onBack: () -> Unit,
        autoDismissAfterMs: Long? = null,
        content: @Composable () -> Unit,
    ) {
        dismiss()
        val lifecycleOwner = OverlayLifecycleOwner().also { it.create() }
        val view = OverlayRoot(service).apply {
            this.onBack = onBack
            isFocusableInTouchMode = true
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            addView(
                ComposeView(service).apply {
                    setContent { EnfocaTheme { content() } }
                },
            )
        }
        try {
            windowManager.addView(view, layoutParams())
        } catch (e: Exception) {
            // Sin permiso de overlay o ventana rechazada: no rompemos el servicio.
            Log.w(TAG, "No se pudo mostrar el overlay", e)
            lifecycleOwner.destroy()
            return
        }
        lifecycleOwner.resume()
        view.requestFocus()
        root = view
        owner = lifecycleOwner
        shownPackage = packageName
        if (autoDismissAfterMs != null) {
            autoDismiss = Runnable { dismiss() }.also { handler.postDelayed(it, autoDismissAfterMs) }
        }
    }

    fun dismiss() {
        autoDismiss?.let(handler::removeCallbacks)
        autoDismiss = null
        root?.let {
            try {
                windowManager.removeViewImmediate(it)
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo quitar el overlay", e)
            }
        }
        owner?.destroy()
        root = null
        owner = null
        shownPackage = null
    }

    private fun layoutParams(): WindowManager.LayoutParams {
        // Con permiso de overlay usamos el tipo estándar; si no, el overlay de accesibilidad
        // (solo disponible para el propio servicio) sigue funcionando.
        val type = if (Settings.canDrawOverlays(service)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private companion object {
        const val TAG = "OverlayController"
    }
}

/** Raíz del overlay: captura el botón Atrás para tratarlo como "Mejor no". */
private class OverlayRoot(context: Context) : FrameLayout(context) {
    var onBack: (() -> Unit)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) onBack?.invoke()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

/** Compose necesita ciclo de vida y estado guardado; un servicio no los tiene, así que los damos a mano. */
private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val viewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    fun create() {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    fun resume() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }
}
