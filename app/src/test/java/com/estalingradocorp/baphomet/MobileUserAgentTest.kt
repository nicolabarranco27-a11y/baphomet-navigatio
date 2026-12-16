package com.estalingradocorp.baphomet

import com.estalingradocorp.baphomet.core.net.MobileUserAgent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El User-Agent es crítico: con el token "wv" (WebView) YouTube sirve su
 * layout de app con el reproductor mini letterboxed y puede bloquear la
 * reproducción. Estos tests fijan ese comportamiento.
 */
class MobileUserAgentTest {

    private val webViewUa =
        "Mozilla/5.0 (Linux; Android 13; moto g72 Build/TQ3A.230805.001; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/158.0.8127.92 " +
            "Mobile Safari/537.36"

    @Test
    fun `removes webview token and safari version`() {
        val ua = MobileUserAgent.build(webViewUa)
        assertFalse(ua.contains("; wv"))
        assertFalse(ua.contains("Version/4.0"))
    }

    @Test
    fun `keeps mobile chrome shape`() {
        val ua = MobileUserAgent.build(webViewUa)
        assertTrue(ua.contains("Mobile Safari"))
        assertTrue(ua.contains("Android 13"))
        assertTrue(ua.contains("moto g72"))
        assertTrue(ua.contains("Chrome/"))
    }

    @Test
    fun `normalizes chrome version to major only`() {
        val ua = MobileUserAgent.build(webViewUa)
        assertTrue(ua.contains("Chrome/158.0.0.0"))
        assertFalse(ua.contains("158.0.8127.92"))
    }

    @Test
    fun `already clean chrome ua is preserved`() {
        val chromeUa =
            "Mozilla/5.0 (Linux; Android 13; moto g72 Build/TQ3A.230805.001) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/158.0.0.0 Mobile Safari/537.36"
        assertEquals(chromeUa, MobileUserAgent.build(chromeUa))
    }

    @Test
    fun `empty ua falls back to a valid chrome mobile ua`() {
        val ua = MobileUserAgent.build("")
        assertEquals(MobileUserAgent.FALLBACK, ua)
        assertFalse(ua.contains("wv"))
    }

    @Test
    fun `extracts chrome major version from ua`() {
        assertEquals(158, MobileUserAgent.chromeMajorVersion(MobileUserAgent.build(webViewUa)))
        assertEquals(126, MobileUserAgent.chromeMajorVersion(MobileUserAgent.FALLBACK))
        assertNull(MobileUserAgent.chromeMajorVersion("Mozilla/5.0 (Linux; Android 13)"))
    }

    @Test
    fun `client hints announce chrome instead of android webview`() {
        val brands = MobileUserAgent.clientHintBrands(158, "158.0.5792.136")
        assertEquals(3, brands.size)

        val chromium = brands.first { it.brand == "Chromium" }
        val chrome = brands.first { it.brand == "Google Chrome" }
        assertEquals("158", chromium.majorVersion)
        assertEquals("158", chrome.majorVersion)
        assertEquals("158.0.5792.136", chromium.fullVersion)
        assertEquals("158.0.5792.136", chrome.fullVersion)

        val grease = brands.first { it.brand == MobileUserAgent.GREASE_BRAND }
        assertEquals("24", grease.majorVersion)
        assertEquals("24.0.0.0", grease.fullVersion)

        assertFalse(brands.any { it.brand.contains("WebView", ignoreCase = true) })
    }

    @Test
    fun `client hints full version falls back to major when webview version is unknown`() {
        val brands = MobileUserAgent.clientHintBrands(158, null)
        assertEquals("158.0.0.0", MobileUserAgent.clientHintFullVersion(158, null))
        assertEquals("158.0.0.0", MobileUserAgent.clientHintFullVersion(158, "  "))
        assertTrue(brands.filter { it.brand != MobileUserAgent.GREASE_BRAND }
            .all { it.fullVersion == "158.0.0.0" })
    }
}
