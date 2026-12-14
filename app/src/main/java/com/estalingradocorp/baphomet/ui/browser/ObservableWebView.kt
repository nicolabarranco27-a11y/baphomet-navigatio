package com.estalingradocorp.baphomet.ui.browser

import android.content.Context
import android.view.View
import android.webkit.WebView
import com.estalingradocorp.baphomet.BuildConfig
import com.estalingradocorp.baphomet.MediaBridge
import com.estalingradocorp.baphomet.MediaPlaybackController

/**
 * WebView que reporta deltas de scroll para ocultar/mostrar la barra inferior
 * y sostiene la reproducción multimedia en segundo plano.
 */
class ObservableWebView(context: Context) : WebView(context) {

    var onScrollDelta: ((Int) -> Unit)? = null

    init {
        // Solo en debug: permite medir el viewport real (innerWidth, DPR, etc.)
        // vía DevTools para diagnosticar el render de páginas como YouTube.
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        // Puente de estado de reproducción (ver MediaPlaybackController).
        addJavascriptInterface(MediaBridge(context.applicationContext), "BaphometMedia")
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        onScrollDelta?.invoke(t - oldt)
    }

    /**
     * Clave para la reproducción con la pantalla apagada: al perder la
     * visibilidad de ventana, Chromium marca la página como "hidden" y el
     * propio sitio (YouTube incluido) pausa el video por la Page Visibility
     * API. Mientras haya contenido reproduciéndose se fuerza "visible" para
     * que el video no se pause; fuera de eso se respeta la visibilidad real.
     */
    override fun onWindowVisibilityChanged(visibility: Int) {
        if (MediaPlaybackController.mediaActive) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }
}
