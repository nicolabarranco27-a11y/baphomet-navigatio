package com.estalingradocorp.baphomet

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Coordinador de reproducción en segundo plano.
 *
 * La página web informa (vía puente JS) si hay video/audio reproduciéndose;
 * solo mientras eso ocurre se mantiene el servicio en primer plano. Así la
 * notificación aparece únicamente cuando hay contenido sonando y desaparece
 * cuando se pausa, sin tarjetas multimedia ni parpadeos.
 */
object MediaPlaybackController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stopJob: Job? = null

    /** true mientras haya contenido multimedia reproduciéndose. */
    @Volatile
    var mediaActive: Boolean = false
        private set

    /** Pausa el contenido multimedia de todas las pestañas (lo setea BrowserScreen). */
    @Volatile
    var pauseMedia: (() -> Unit)? = null

    fun onMediaStateChanged(context: Context, playing: Boolean) {
        val app = context.applicationContext
        stopJob?.cancel()
        stopJob = null
        if (playing) {
            mediaActive = true
            MediaPlaybackService.start(app)
        } else {
            // Pequeña espera: en videos con buffering se disparan pausas breves.
            stopJob = scope.launch {
                delay(2500)
                mediaActive = false
                MediaPlaybackService.stop(app)
            }
        }
    }

    /** Detiene el servicio inmediatamente (al ir al Inicio o salir del navegador). */
    fun stopNow(context: Context) {
        stopJob?.cancel()
        stopJob = null
        mediaActive = false
        MediaPlaybackService.stop(context.applicationContext)
    }

    /** Acción del botón "Detener" de la notificación: pausa el contenido real. */
    fun pauseAll() {
        pauseMedia?.invoke()
    }
}
