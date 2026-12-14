package com.estalingradocorp.baphomet.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.estalingradocorp.baphomet.ui.browser.SearchEngine
import com.estalingradocorp.baphomet.ui.browser.ThemeMode
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "baphomet_settings")

/**
 * Persistencia de ajustes del navegador (DataStore Preferences).
 * Serialización JSON robusta: ningún delimitador puede corromper los datos.
 */
class PreferencesRepository(private val context: Context) {

    companion object {
        private val KEY_SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val KEY_AD_BLOCK = booleanPreferencesKey("adblock_enabled")
        private val KEY_QUICK_LINKS = stringPreferencesKey("quick_links")
        private val KEY_HISTORY = stringPreferencesKey("history")
        private val KEY_TABS = stringPreferencesKey("tabs")
        private val KEY_ACTIVE_TAB_ID = stringPreferencesKey("active_tab_id")
        private val KEY_FAVORITES = stringPreferencesKey("favorites")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_HTTPS_ONLY = booleanPreferencesKey("https_only")
        private val KEY_CLEAR_ON_EXIT = booleanPreferencesKey("clear_on_exit")
        private val KEY_DOWNLOADS = stringPreferencesKey("downloads")
    }

    // ── Search engine ──────────────────────────────────────────────

    suspend fun loadSearchEngine(): SearchEngine {
        val prefs = context.dataStore.data.first()
        val name = prefs[KEY_SEARCH_ENGINE]
        return SearchEngine.entries.firstOrNull { it.name == name } ?: SearchEngine.GOOGLE
    }

    suspend fun saveSearchEngine(engine: SearchEngine) {
        context.dataStore.edit { it[KEY_SEARCH_ENGINE] = engine.name }
    }

    // ── Ad block ───────────────────────────────────────────────────

    suspend fun loadAdBlockEnabled(): Boolean {
        return context.dataStore.data.first()[KEY_AD_BLOCK] ?: true
    }

    suspend fun saveAdBlockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AD_BLOCK] = enabled }
    }

    // ── Quick links (JSON) ─────────────────────────────────────────

    suspend fun loadQuickLinks(): List<Pair<String, String>>? {
        val raw = context.dataStore.data.first()[KEY_QUICK_LINKS] ?: return null
        if (raw.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = obj.optString("t")
                val url = obj.optString("u")
                if (title.isNotEmpty() && url.isNotEmpty()) title to url else null
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveQuickLinks(links: List<Pair<String, String>>) {
        val arr = JSONArray()
        links.forEach { (title, url) ->
            val obj = JSONObject()
            obj.put("t", title)
            obj.put("u", url)
            arr.put(obj)
        }
        context.dataStore.edit { it[KEY_QUICK_LINKS] = arr.toString() }
    }

    // ── History (JSON) ─────────────────────────────────────────────

    suspend fun loadHistory(): List<com.estalingradocorp.baphomet.ui.browser.HistoryEntry> {
        val raw = context.dataStore.data.first()[KEY_HISTORY] ?: return emptyList()
        if (raw.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                com.estalingradocorp.baphomet.ui.browser.HistoryEntry(
                    title = obj.optString("t"),
                    url = obj.optString("u"),
                    timestamp = obj.optLong("ts", 0L)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveHistory(history: List<com.estalingradocorp.baphomet.ui.browser.HistoryEntry>) {
        val arr = JSONArray()
        history.forEach { entry ->
            val obj = JSONObject()
            obj.put("t", entry.title)
            obj.put("u", entry.url)
            obj.put("ts", entry.timestamp)
            arr.put(obj)
        }
        context.dataStore.edit { it[KEY_HISTORY] = arr.toString() }
    }

    // ── Tabs (JSON) ────────────────────────────────────────────────

    suspend fun loadTabs(): List<com.estalingradocorp.baphomet.ui.browser.BrowserTab> {
        val raw = context.dataStore.data.first()[KEY_TABS] ?: return emptyList()
        if (raw.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id")
                if (id.isEmpty()) return@mapNotNull null
                com.estalingradocorp.baphomet.ui.browser.BrowserTab(
                    id = id,
                    initialUrl = obj.optString("url"),
                    isPrivate = false // Nunca se restauran pestañas privadas.
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveTabs(tabs: List<com.estalingradocorp.baphomet.ui.browser.StoredTab>) {
        context.dataStore.edit { it[KEY_TABS] = serializeTabs(tabs) }
    }

    /** Guarda la sesión completa de forma atómica para evitar pestaña activa huérfana. */
    suspend fun saveSession(
        tabs: List<com.estalingradocorp.baphomet.ui.browser.StoredTab>,
        activeTabId: String
    ) {
        val serializedTabs = serializeTabs(tabs)
        context.dataStore.edit {
            it[KEY_TABS] = serializedTabs
            it[KEY_ACTIVE_TAB_ID] = activeTabId
        }
    }

    // ── Active tab ─────────────────────────────────────────────────

    suspend fun loadActiveTabId(): String? {
        return context.dataStore.data.first()[KEY_ACTIVE_TAB_ID]
    }

    suspend fun saveActiveTabId(id: String) {
        context.dataStore.edit { it[KEY_ACTIVE_TAB_ID] = id }
    }

    // ── Favorites (JSON) ───────────────────────────────────────────

    suspend fun loadFavorites(): List<com.estalingradocorp.baphomet.ui.browser.Favorite> {
        val raw = context.dataStore.data.first()[KEY_FAVORITES] ?: return emptyList()
        if (raw.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                com.estalingradocorp.baphomet.ui.browser.Favorite(
                    title = obj.optString("t"),
                    url = obj.optString("u")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveFavorites(favorites: List<com.estalingradocorp.baphomet.ui.browser.Favorite>) {
        val arr = JSONArray()
        favorites.forEach { fav ->
            val obj = JSONObject()
            obj.put("t", fav.title)
            obj.put("u", fav.url)
            arr.put(obj)
        }
        context.dataStore.edit { it[KEY_FAVORITES] = arr.toString() }
    }

    // ── Downloads (JSON; las descargas privadas no llegan aquí) ─────

    suspend fun loadDownloads(): List<com.estalingradocorp.baphomet.ui.browser.DownloadItem> {
        val raw = context.dataStore.data.first()[KEY_DOWNLOADS] ?: return emptyList()
        if (raw.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("n")
                val url = obj.optString("u")
                if (name.isEmpty() || url.isEmpty()) return@mapNotNull null
                com.estalingradocorp.baphomet.ui.browser.DownloadItem(
                    fileName = name,
                    url = url,
                    timestamp = obj.optLong("ts", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveDownloads(downloads: List<com.estalingradocorp.baphomet.ui.browser.DownloadItem>) {
        val arr = JSONArray()
        downloads.filterNot { it.isPrivate }.forEach { item ->
            arr.put(JSONObject().apply {
                put("n", item.fileName)
                put("u", item.url)
                put("ts", item.timestamp)
            })
        }
        context.dataStore.edit { it[KEY_DOWNLOADS] = arr.toString() }
    }

    // ── Settings persistence ───────────────────────────────────────

    suspend fun loadThemeMode(): ThemeMode {
        val name = context.dataStore.data.first()[KEY_THEME_MODE]
        return ThemeMode.entries.firstOrNull { it.name == name } ?: ThemeMode.System
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun loadHttpsOnly(): Boolean {
        return context.dataStore.data.first()[KEY_HTTPS_ONLY] ?: false
    }

    suspend fun saveHttpsOnly(enabled: Boolean) {
        context.dataStore.edit { it[KEY_HTTPS_ONLY] = enabled }
    }

    suspend fun loadClearHistoryOnExit(): Boolean {
        return context.dataStore.data.first()[KEY_CLEAR_ON_EXIT] ?: false
    }

    suspend fun saveClearHistoryOnExit(enabled: Boolean) {
        context.dataStore.edit { it[KEY_CLEAR_ON_EXIT] = enabled }
    }

    private fun serializeTabs(
        tabs: List<com.estalingradocorp.baphomet.ui.browser.StoredTab>
    ): String {
        val arr = JSONArray()
        // Las pestañas privadas nunca se escriben en disco.
        tabs.filterNot { it.isPrivate }.forEach { tab ->
            arr.put(JSONObject().apply {
                put("id", tab.id)
                put("url", tab.url)
                put("priv", false)
            })
        }
        return arr.toString()
    }
}