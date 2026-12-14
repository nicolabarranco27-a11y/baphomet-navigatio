package com.estalingradocorp.baphomet

import com.estalingradocorp.baphomet.core.privacy.AdBlockEngine
import com.estalingradocorp.baphomet.ui.browser.BrowserState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AdBlockEngineTest {

    @Test
    fun `classify detects ad domains`() {
        assertEquals(
            AdBlockEngine.DomainType.AD,
            AdBlockEngine.classify("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js")
        )
        assertEquals(
            AdBlockEngine.DomainType.AD,
            AdBlockEngine.classify("https://adservice.google.com/adsid/integrator.js")
        )
    }

    @Test
    fun `classify detects tracker domains`() {
        assertEquals(
            AdBlockEngine.DomainType.TRACKER,
            AdBlockEngine.classify("https://www.google-analytics.com/analytics.js")
        )
        assertNotNull(
            AdBlockEngine.classify("https://connect.facebook.net/en_US/fbevents.js")
        )
    }

    @Test
    fun `classify allows normal resources`() {
        assertNull(AdBlockEngine.classify("https://estalingradocorp.github.io/app.js"))
        assertNull(AdBlockEngine.classify("https://www.youtube.com/s/player/abc/player_ias.vflset/en_US/base.js"))
    }

    @Test
    fun `classify does not block lookalikes or youtube media`() {
        assertNull(AdBlockEngine.classify("https://notdoubleclick.net/video.mp4"))
        assertNull(AdBlockEngine.classify("https://rr1---sn.googlevideo.com/videoplayback"))
    }

    @Test
    fun `blockedResource returns empty body for blocked url`() {
        val res = AdBlockEngine.blockedResource("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js")
        assertEquals(0, res.body.size)
    }
}

class NormalizeUrlTest {

    private fun normalize(input: String): String {
        val state = BrowserState()
        return state.normalizeUrl(input)
    }

    @Test
    fun `keeps http and https as is`() {
        assertEquals("http://example.com", normalize("http://example.com"))
        assertEquals("https://example.com", normalize("https://example.com"))
    }

    @Test
    fun `adds https to bare domains`() {
        assertEquals("https://example.com", normalize("example.com"))
        assertEquals("https://sub.example.org/page", normalize("sub.example.org/page"))
    }

    @Test
    fun `treats plain text as search query`() {
        val result = normalize("hola mundo")
        assert(result.startsWith("https://")) { "Expected https search URL, got $result" }
        assert(result.contains("hola+mundo") || result.contains("hola%20mundo")) {
            "Query not encoded: $result"
        }
    }

    @Test
    fun `https only upgrades direct http navigation`() {
        val state = BrowserState()
        state.updateHttpsOnly(true)
        assertEquals("https://example.com/page", state.normalizeUrl("http://example.com/page"))
    }

    @Test
    fun `keeps external schemes and ignores blank input`() {
        val state = BrowserState()
        assertEquals("mailto:user@example.com", state.normalizeUrl("mailto:user@example.com"))
        assertEquals("tel:+123", state.normalizeUrl("tel:+123"))
        assertEquals("", state.normalizeUrl("   "))
    }
}

class BrowserStateTest {

    @Test
    fun `remove favorite updates source of truth`() {
        val state = BrowserState()
        state.toggleFavorite("Example", "https://example.com")
        assert(state.isFavorite("https://example.com"))
        state.removeFavorite("https://example.com")
        assert(!state.isFavorite("https://example.com"))
    }

    @Test
    fun `private and internal pages never enter history`() {
        val state = BrowserState()
        state.addHistory("Secret", "https://example.com", isPrivate = true)
        state.addHistory("Blank", "about:blank", isPrivate = false)
        state.addHistory("Public", "https://example.com", isPrivate = false)
        assertEquals(1, state.history.size)
        assertEquals("Public", state.history.first().title)
    }

    @Test
    fun `invalid tab selection does not corrupt active tab`() {
        val state = BrowserState()
        val active = state.currentTabId
        state.selectTab("missing")
        assertEquals(active, state.currentTabId)
    }

    @Test
    fun `close all leaves one usable tab`() {
        val state = BrowserState()
        state.newTab()
        state.newTab(private = true)
        state.closeAllTabs()
        assertEquals(1, state.tabs.size)
        assertEquals(state.tabs.first().id, state.currentTabId)
        assert(!state.currentTab.isPrivate)
    }
}
