package com.estalingradocorp.baphomet

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class BaphometApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Inicialización global en checkpoints posteriores.
    }
}
