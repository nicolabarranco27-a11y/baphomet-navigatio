package com.estalingradocorp.baphomet

import android.content.Context
import android.webkit.JavascriptInterface

/**
 * Puente JS → Android inyectado en cada WebView.
 *
 * La página (incluido YouTube como SPA) informa si hay contenido multimedia
 * reproduciéndose; con eso se decide si el servicio en primer plano debe
 * seguir vivo. Expone una sola función, sin datos del usuario.
 */
class MediaBridge(context: Context) {

    private val appContext = context.applicationContext

    @JavascriptInterface
    fun setPlaying(playing: Boolean) {
        MediaPlaybackController.onMediaStateChanged(appContext, playing)
    }
}
