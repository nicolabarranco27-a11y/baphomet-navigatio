package com.estalingradocorp.baphomet.ui.browser

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.UUID

/** Pestaña de navegación (estado puro, sin referencia a Views). */
class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    initialUrl: String = "",
    val isPrivate: Boolean = false
) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f) // 0f..1f
    var hasError by mutableStateOf(false)
    var favicon by mutableStateOf<Bitmap?>(null)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)

    /** Se incrementa para recrear el WebView si Android mata su proceso de render. */
    var rendererVersion by mutableIntStateOf(0)
        private set

    fun onRendererGone() {
        rendererVersion++
    }

    fun updateNavState(view: android.webkit.WebView?) {
        canGoBack = view?.canGoBack() ?: false
        canGoForward = view?.canGoForward() ?: false
    }

    /** true cuando la pestaña no cargó todavía ninguna página (Home). */
    val isHome: Boolean get() = url.isBlank()
}

data class StoredTab(val id: String, val url: String, val isPrivate: Boolean)

data class HistoryEntry(
    val title: String,
    val url: String,
    val timestamp: Long
)

data class Favorite(val title: String, val url: String)

data class DownloadItem(
    val fileName: String,
    val url: String,
    val timestamp: Long,
    val isPrivate: Boolean = false
)

enum class AppScreen { Browser, History, Favorites, Settings }

enum class ThemeMode { System, Dark, Light }

private val externalSchemeRegex = Regex(
    "^(mailto|tel|sms|geo|market|intent|youtube):.*",
    RegexOption.IGNORE_CASE
)

enum class SearchEngine(val label: String, val queryBase: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BRAVE("Brave Search", "https://search.brave.com/search?q="),
    BING("Bing", "https://www.bing.com/search?q=")
}

/**
 * Estado central del navegador (in-memory).
 * La persistencia (Room/DataStore) se incorpora en etapas posteriores.
 */
class BrowserState {
    val tabs = mutableStateListOf<BrowserTab>()
    var currentTabId by mutableStateOf("")
        private set
    var currentScreen by mutableStateOf(AppScreen.Browser)

    var addressBarBounds by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    var addressSuggestionsBounds by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)

    val history = mutableStateListOf<HistoryEntry>()
    val favorites = mutableStateListOf<Favorite>()
    val downloads = mutableStateListOf<DownloadItem>()

    /** Versión de los datos: cambia en cada mutación para invalidar caches de UI. */
    var dataVersion by mutableIntStateOf(0)
        private set
    private fun bumpDataVersion() {
        dataVersion++
    }

    /** Datos modificados durante la carga inicial; se combinan por categoría. */
    private enum class StoredData {
        SEARCH_ENGINE, AD_BLOCK, THEME, HTTPS_ONLY, CLEAR_ON_EXIT,
        QUICK_LINKS, HISTORY, FAVORITES, TABS, DOWNLOADS
    }

    private val dirtyData = mutableSetOf<StoredData>()
    private var persistenceReady = false

    private fun markDirty(data: StoredData) {
        dirtyData += data
    }

    var themeMode by mutableStateOf(ThemeMode.System)
        private set
    var httpsOnly by mutableStateOf(false)
        private set
    var clearHistoryOnExit by mutableStateOf(false)
        private set
    private var _adBlockEnabled by mutableStateOf(true)
    var adBlockVersion by mutableIntStateOf(0)
        private set
    var isAdBlockEnabled: Boolean
        get() = _adBlockEnabled
        set(value) {
            if (_adBlockEnabled != value) adBlockVersion++
            _adBlockEnabled = value
            markDirty(StoredData.AD_BLOCK)
            launchPersistence { prefs?.saveAdBlockEnabled(value) }
        }

    private val _adsBlockedCount = mutableIntStateOf(0)
    val adsBlockedCount: Int get() = _adsBlockedCount.intValue
    private val _trackersBlockedCount = mutableIntStateOf(0)
    val trackersBlockedCount: Int get() = _trackersBlockedCount.intValue

    var prefs: com.estalingradocorp.baphomet.core.data.PreferencesRepository? = null

    /**
     * Scope propio de persistencia (SupervisorJob, no ligado a la composición).
     * Si se usara el scope de `rememberCoroutineScope`, cerrar la pantalla o la app
     * podía cancelar la escritura y perder quick links, favoritos, etc.
     */
    private var persistenceScope: kotlinx.coroutines.CoroutineScope? = null

    /**
     * Nunca escribe antes de leer el estado inicial: una pulsación rápida al abrir
     * la app no puede reemplazar los datos guardados por una pestaña vacía.
     */
    private fun launchPersistence(block: suspend () -> Unit) {
        if (!persistenceReady) return
        persistenceScope?.launch {
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { block() }
            } catch (_: Exception) {
                // Un fallo de E/S no debe cerrar el navegador.
            }
        }
    }

    /** Reintenta datos modificados y espera las escrituras desde MainActivity. */
    suspend fun flushPersistence() {
        val job = persistenceScope?.coroutineContext?.get(kotlinx.coroutines.Job) ?: return
        if (persistenceReady) flushDirtyPersistence()
        while (true) {
            val pending = job.children.toList()
            if (pending.isEmpty()) return
            pending.joinAll()
        }
    }

    private var _searchEngine by mutableStateOf(SearchEngine.GOOGLE)
    var selectedSearchEngine: SearchEngine
        get() = _searchEngine
        set(value) {
            _searchEngine = value
            markDirty(StoredData.SEARCH_ENGINE)
            launchPersistence { prefs?.saveSearchEngine(value) }
        }

    /** Acceso directos del Speed Dial (title → url), persistentes. */
    val quickLinks = mutableStateListOf<Pair<String, String>>()

    /** Carga la configuración persistida. Llamar una vez desde MainActivity. */
    fun attachPersistence(
        repository: com.estalingradocorp.baphomet.core.data.PreferencesRepository
    ) {
        if (persistenceScope != null) return
        prefs = repository
        val scope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate
        ).also { persistenceScope = it }
        scope.launch {
            try {
                val engine = repository.loadSearchEngine()
                val adBlock = repository.loadAdBlockEnabled()
                val theme = repository.loadThemeMode()
                val https = repository.loadHttpsOnly()
                val clearOnExit = repository.loadClearHistoryOnExit()
                val storedQuickLinks = repository.loadQuickLinks()
                val storedHistory = repository.loadHistory()
                val storedFavorites = repository.loadFavorites()
                val storedTabs = repository.loadTabs()
                val storedActiveId = repository.loadActiveTabId()
                val storedDownloads = repository.loadDownloads()

                // Solo se restaura lo que el usuario no modificó durante la carga.
                if (StoredData.SEARCH_ENGINE !in dirtyData) _searchEngine = engine
                if (StoredData.AD_BLOCK !in dirtyData) _adBlockEnabled = adBlock
                if (StoredData.THEME !in dirtyData) themeMode = theme
                if (StoredData.HTTPS_ONLY !in dirtyData) httpsOnly = https
                if (StoredData.CLEAR_ON_EXIT !in dirtyData) clearHistoryOnExit = clearOnExit

                if (StoredData.QUICK_LINKS !in dirtyData) {
                    quickLinks.clear()
                    if (storedQuickLinks == null) {
                        quickLinks.add(
                            "EstalingradoCorp" to
                                "https://estalingradocorp.github.io/EstalingradoCorp/index.html#"
                        )
                        markDirty(StoredData.QUICK_LINKS)
                    } else {
                        quickLinks.addAll(storedQuickLinks)
                    }
                }
                if (StoredData.HISTORY !in dirtyData) {
                    history.clear()
                    history.addAll(storedHistory)
                }
                if (StoredData.FAVORITES !in dirtyData) {
                    favorites.clear()
                    favorites.addAll(storedFavorites)
                }
                if (StoredData.DOWNLOADS !in dirtyData) {
                    downloads.clear()
                    downloads.addAll(storedDownloads)
                }
                if (StoredData.TABS !in dirtyData && storedTabs.isNotEmpty()) {
                    tabs.clear()
                    tabs.addAll(storedTabs)
                    currentTabId = if (storedActiveId != null && tabs.any { it.id == storedActiveId }) {
                        storedActiveId
                    } else {
                        tabs.first().id
                    }
                }
            } catch (_: Exception) {
                // Conserva el estado en memoria y permite reintentar las escrituras.
            } finally {
                persistenceReady = true
                flushDirtyPersistence()
                bumpDataVersion()
            }
        }
    }

    /** Guarda cambios hechos antes de terminar la lectura inicial. */
    private fun flushDirtyPersistence() {
        dirtyData.forEach { data ->
            when (data) {
                StoredData.SEARCH_ENGINE -> {
                    val value = selectedSearchEngine
                    launchPersistence { prefs?.saveSearchEngine(value) }
                }
                StoredData.AD_BLOCK -> {
                    val value = isAdBlockEnabled
                    launchPersistence { prefs?.saveAdBlockEnabled(value) }
                }
                StoredData.THEME -> {
                    val value = themeMode
                    launchPersistence { prefs?.saveThemeMode(value) }
                }
                StoredData.HTTPS_ONLY -> {
                    val value = httpsOnly
                    launchPersistence { prefs?.saveHttpsOnly(value) }
                }
                StoredData.CLEAR_ON_EXIT -> {
                    val value = clearHistoryOnExit
                    launchPersistence { prefs?.saveClearHistoryOnExit(value) }
                }
                StoredData.QUICK_LINKS -> persistQuickLinks()
                StoredData.HISTORY -> persistHistory()
                StoredData.FAVORITES -> persistFavorites()
                StoredData.TABS -> writeTabs(tabs.toList(), currentTabId)
                StoredData.DOWNLOADS -> persistDownloads()
            }
        }
    }

    /** Sello temporal para disparar la purga de sesión desde Home. */
    var purgeTrigger by mutableLongStateOf(0L)
    var privateSessionClosedTrigger by mutableLongStateOf(0L)
        private set

    /**
     * Se llama desde el thread del WebView (shouldInterceptRequest).
     * Usa un Handler para publicar en el main thread y evitar crashes de Compose.
     */
    private val mainHandler by lazy {
        android.os.Handler(android.os.Looper.getMainLooper())
    }

    fun recordBlocked(ad: Boolean) {
        mainHandler.post {
            if (ad) _adsBlockedCount.intValue++ else _trackersBlockedCount.intValue++
        }
    }

    fun requestPurge() {
        _adsBlockedCount.intValue = 0
        _trackersBlockedCount.intValue = 0
        purgeTrigger = System.currentTimeMillis()
    }

    // ── Setters con persistencia para settings ─────────────────────

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        markDirty(StoredData.THEME)
        launchPersistence { prefs?.saveThemeMode(mode) }
    }

    fun updateHttpsOnly(enabled: Boolean) {
        httpsOnly = enabled
        markDirty(StoredData.HTTPS_ONLY)
        launchPersistence { prefs?.saveHttpsOnly(enabled) }
    }

    fun updateClearHistoryOnExit(enabled: Boolean) {
        clearHistoryOnExit = enabled
        markDirty(StoredData.CLEAR_ON_EXIT)
        launchPersistence { prefs?.saveClearHistoryOnExit(enabled) }
    }

    fun addQuickLink(title: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        val cleanTitle = title.trim().ifBlank { cleanUrl }
        // Misma URL: actualizar el título en vez de duplicar el acceso.
        quickLinks.removeAll { it.second == cleanUrl }
        quickLinks.add(cleanTitle to cleanUrl)
        markDirty(StoredData.QUICK_LINKS)
        bumpDataVersion()
        persistQuickLinks()
    }

    fun removeQuickLink(link: Pair<String, String>) {
        quickLinks.remove(link)
        markDirty(StoredData.QUICK_LINKS)
        bumpDataVersion()
        persistQuickLinks()
    }

    fun updateQuickLink(old: Pair<String, String>, newTitle: String, newUrl: String) {
        val cleanUrl = newUrl.trim()
        if (cleanUrl.isEmpty()) return
        val index = quickLinks.indexOfFirst { it == old }
        if (index < 0) return
        val cleanTitle = newTitle.trim().ifBlank { cleanUrl }
        // Si la URL cambia, evita duplicar el destino (conserva la entrada editada).
        quickLinks.removeAll { it.second == cleanUrl && it != old }
        quickLinks[index] = cleanTitle to cleanUrl
        markDirty(StoredData.QUICK_LINKS)
        bumpDataVersion()
        persistQuickLinks()
    }

    private fun persistQuickLinks() {
        // Snapshot inmediato: la lista puede mutar antes de que el coroutine despierte.
        val snapshot = quickLinks.toList()
        launchPersistence { prefs?.saveQuickLinks(snapshot) }
    }

    private fun persistHistory() {
        val snapshot = history.toList()
        launchPersistence { prefs?.saveHistory(snapshot) }
    }

    private fun persistFavorites() {
        val snapshot = favorites.toList()
        launchPersistence { prefs?.saveFavorites(snapshot) }
    }

    private fun persistDownloads() {
        // Doble barrera: una descarga normal posterior nunca arrastra registros privados.
        val snapshot = downloads.filterNot { it.isPrivate }
        launchPersistence { prefs?.saveDownloads(snapshot) }
    }

    fun persistTabs() {
        markDirty(StoredData.TABS)
        writeTabs(tabs.toList(), currentTabId)
    }

    private fun writeTabs(tabSnapshot: List<BrowserTab>, activeId: String) {
        // Copia de valores, no referencias a objetos Compose mutables.
        val immutableSnapshot = tabSnapshot.map { StoredTab(it.id, it.url, it.isPrivate) }
        // URL activa y lista se guardan en una sola transacción de DataStore.
        launchPersistence { prefs?.saveSession(immutableSnapshot, activeId) }
    }

    var addressEditing by mutableStateOf(false)
    var editingText by mutableStateOf("")
    var showDownloads by mutableStateOf(false)

    /** Fallback compartido: evita crear un tab fantasma nuevo en cada acceso. */
    private val fallbackTab = BrowserTab(id = "temp_init")

    val currentTab: BrowserTab
        get() = tabs.firstOrNull { it.id == currentTabId } ?: tabs.firstOrNull() ?: fallbackTab

    init {
        // Pestaña inicial reemplazable por la sesión restaurada desde disco.
        val initialTab = BrowserTab()
        tabs.add(initialTab)
        currentTabId = initialTab.id
    }

    fun newTab(private: Boolean = false) {
        val tab = BrowserTab(isPrivate = private)
        tabs.add(tab)
        currentTabId = tab.id
        currentScreen = AppScreen.Browser
        persistTabs()
    }

    fun selectTab(id: String) {
        if (tabs.none { it.id == id }) return
        currentTabId = id
        currentScreen = AppScreen.Browser
        persistTabs()
    }

    fun nextTab() {
        val index = tabs.indexOfFirst { it.id == currentTabId }
        if (tabs.size > 1) {
            selectTab(tabs[(index + 1) % tabs.size].id)
        }
    }

    fun prevTab() {
        val index = tabs.indexOfFirst { it.id == currentTabId }
        if (tabs.size > 1) {
            selectTab(tabs[(index - 1 + tabs.size) % tabs.size].id)
        }
    }

    fun closeTab(id: String) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val wasPrivate = tabs[index].isPrivate
        tabs.removeAt(index)
        if (wasPrivate && tabs.none { it.isPrivate }) {
            privateSessionClosedTrigger = System.currentTimeMillis()
        }
        if (tabs.isEmpty()) {
            newTab()
            return
        }
        if (currentTabId == id) {
            currentTabId = tabs[(index - 1).coerceAtLeast(0)].id
        }
        persistTabs()
    }

    fun closeAllTabs() {
        val hadPrivateTabs = tabs.any { it.isPrivate }
        tabs.clear()
        if (hadPrivateTabs) privateSessionClosedTrigger = System.currentTimeMillis()
        newTab()
    }

    fun navigate(url: String) {
        val tab = currentTab
        val normalized = normalizeUrl(url)
        tab.url = normalized
        tab.hasError = false
        addressEditing = false
        reloadTrigger = System.currentTimeMillis()
        persistTabs()
    }

    /** Cambia con cada "navigate" para que BrowserScreen dispare la carga. */
    var reloadTrigger by mutableLongStateOf(0L)

    fun isFavorite(url: String): Boolean = favorites.any { it.url == url }

    fun toggleFavorite(title: String, url: String) {
        if (isFavorite(url)) favorites.removeAll { it.url == url }
        else favorites.add(Favorite(title.ifBlank { url }, url))
        markDirty(StoredData.FAVORITES)
        bumpDataVersion()
        persistFavorites()
    }

    fun removeFavorite(url: String) {
        if (favorites.removeAll { it.url == url }) {
            markDirty(StoredData.FAVORITES)
            bumpDataVersion()
            persistFavorites()
        }
    }

    fun addHistory(title: String, url: String, isPrivate: Boolean) {
        if (isPrivate || (!url.startsWith("http://") && !url.startsWith("https://"))) return
        // Evitar duplicados: si la URL ya existe, la movemos al principio
        history.removeAll { it.url == url }
        history.add(0, HistoryEntry(title.ifBlank { url }, url, System.currentTimeMillis()))

        // Limitar tamaño del historial para optimizar persistencia
        if (history.size > 500) {
            val toRemove = history.size - 500
            repeat(toRemove) { history.removeAt(history.size - 1) }
        }
        markDirty(StoredData.HISTORY)
        bumpDataVersion()
        persistHistory()
    }

    fun removeHistoryEntry(entry: HistoryEntry) {
        history.remove(entry)
        markDirty(StoredData.HISTORY)
        bumpDataVersion()
        persistHistory()
    }

    fun clearHistory() {
        history.clear()
        markDirty(StoredData.HISTORY)
        bumpDataVersion()
        persistHistory()
    }

    fun addDownload(url: String, fileName: String, isPrivate: Boolean) {
        downloads.add(0, DownloadItem(fileName, url, System.currentTimeMillis(), isPrivate))
        if (downloads.size > 200) {
            downloads.removeAt(downloads.lastIndex)
        }
        bumpDataVersion()
        // Las descargas privadas existen solo durante la sesión actual.
        if (isPrivate) return
        markDirty(StoredData.DOWNLOADS)
        persistDownloads()
    }

    fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        return when {
            trimmed.isEmpty() -> ""
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) ->
                if (httpsOnly) "https://${trimmed.substringAfter("://")}" else trimmed
            trimmed.matches(externalSchemeRegex) -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> selectedSearchEngine.queryBase +
                java.net.URLEncoder.encode(trimmed, Charsets.UTF_8.name())
        }
    }
}
