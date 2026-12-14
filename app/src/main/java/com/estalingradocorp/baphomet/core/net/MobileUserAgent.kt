package com.estalingradocorp.baphomet.core.net

/**
 * User-Agent del navegador.
 *
 * El User-Agent por defecto de Android WebView incluye el token "wv"
 * (WebView) y "Version/4.0". Con esos tokens:
 *  - YouTube detecta un WebView y sirve su layout "estilo app": reproductor
 *    mini letterboxed (con barras negras a los lados) en lugar del layout web
 *    móvil 16:9 a pantalla completa.
 *  - YouTube puede bloquear la reproducción ("la reproducción en otras
 *    aplicaciones está deshabilitada") por tratarse de un WebView genérico.
 *
 * Quitando esos tokens el sitio se comporta igual que en Chrome o Brave
 * (mismo motor, mismo UA de Chrome móvil).
 */
object MobileUserAgent {

    const val FALLBACK: String =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Mobile Safari/537.36"

    /** Construye el UA de Chrome móvil a partir del UA real del dispositivo. */
    fun build(defaultUserAgent: String?): String {
        val base = defaultUserAgent?.trim().orEmpty()
        if (base.isBlank()) return FALLBACK
        val cleaned = base
            .replace("; wv", "")
            .replace("Version/4.0 ", "")
            .replace("Version/4.0", "")
            .replace(Regex("Chrome/(\\d+)\\.\\d+\\.\\d+\\.\\d+"), "Chrome/$1.0.0.0")
            .trim()
        return cleaned.ifBlank { FALLBACK }
    }
}
