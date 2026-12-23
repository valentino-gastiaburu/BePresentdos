package com.chiddinos.enfoca.pause

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow

sealed interface PauseEvent {
    /** La pantalla de pausa llegó a mostrarse (confirma que Android permitió abrirla). */
    data class Shown(val packageName: String) : PauseEvent

    /** El usuario eligió abrir (o usó emergencia): ya quedó registrado hasta [allowedUntil]. */
    data class Opened(val packageName: String, val allowedUntil: Long) : PauseEvent

    /** El usuario eligió "Mejor no" (la pantalla ya lo llevó al inicio). */
    data class Left(val packageName: String) : PauseEvent

    /** La pantalla de pausa se cerró por cualquier motivo (Home, recientes, pantalla apagada...). */
    data class Closed(val packageName: String) : PauseEvent
}

/** Canal en memoria entre el servicio de accesibilidad y la pantalla de pausa (mismo proceso). */
@Singleton
class PauseBridge @Inject constructor() {
    val events = MutableSharedFlow<PauseEvent>(extraBufferCapacity = 32)
}
