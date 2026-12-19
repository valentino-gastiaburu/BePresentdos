package com.enfoca.app

import android.app.Application
import com.enfoca.app.blocking.BlockCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class EnfocaApp : Application() {
    @Inject lateinit var coordinator: BlockCoordinator

    override fun onCreate() {
        super.onCreate()
        // Tras reiniciar (o al abrir la app) reprograma alarmas y el servicio en primer plano si aplica.
        coordinator.refreshAsync()
    }
}
