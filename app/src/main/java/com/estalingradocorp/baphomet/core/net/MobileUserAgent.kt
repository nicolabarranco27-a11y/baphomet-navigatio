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

    /**
     * Versión mayor de Chrome que declara el User-Agent (por ejemplo, 158).
     * Devuelve `null` si el UA no menciona ninguna versión de Chrome.
     */
    fun chromeMajorVersion(userAgent: String?): Int? =
        Regex("Chrome/(\\d+)").find(userAgent.orEmpty())
            ?.groupValues?.getOrNull(1)
            ?.toIntOrNull()

    /**
     * Versión completa del motor para los Client Hints: la del WebView
     * instalado (`versionName`) o, si no se conoce, `$majorVersion.0.0.0`.
     */
    fun clientHintFullVersion(majorVersion: Int, webViewVersion: String?): String =
        webViewVersion?.trim()?.takeIf { it.isNotEmpty() } ?: "$majorVersion.0.0.0"

    /**
     * Marcas que se anuncian en los Client Hints (`Sec-CH-UA`).
     *
     * El WebView se anuncia por defecto como "Android WebView"; en su lugar se
     * declara Chrome con la misma versión mayor que el User-Agent, más la marca
     * GREASE `Not.A/Brand` que exige el formato de Client Hints.
     */
    fun clientHintBrands(majorVersion: Int, webViewVersion: String?): List<Brand> {
        val fullVersion = clientHintFullVersion(majorVersion, webViewVersion)
        return listOf(
            Brand("Chromium", majorVersion.toString(), fullVersion),
            Brand("Google Chrome", majorVersion.toString(), fullVersion),
            Brand(GREASE_BRAND, GREASE_MAJOR_VERSION, GREASE_FULL_VERSION)
        )
    }

    /** Marca GREASE que se incluye en la lista de marcas de Client Hints. */
    const val GREASE_BRAND: String = "Not.A/Brand"

    /** Versión mayor de la marca GREASE. */
    const val GREASE_MAJOR_VERSION: String = "24"

    /** Versión completa de la marca GREASE. */
    const val GREASE_FULL_VERSION: String = "24.0.0.0"

    /** Una marca de Client Hints: nombre, versión mayor y versión completa. */
    data class Brand(
        val brand: String,
        val majorVersion: String,
        val fullVersion: String
    )
}
