package com.estalingradocorp.baphomet

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.estalingradocorp.baphomet.core.theme.BaphometTheme
import com.estalingradocorp.baphomet.ui.browser.AppScreen
import com.estalingradocorp.baphomet.ui.browser.BrowserScreen
import com.estalingradocorp.baphomet.ui.browser.BrowserState
import com.estalingradocorp.baphomet.ui.browser.ObservableWebView
import com.estalingradocorp.baphomet.ui.browser.ThemeMode
import com.estalingradocorp.baphomet.ui.favorites.FavoritesScreen
import com.estalingradocorp.baphomet.ui.history.HistoryScreen
import com.estalingradocorp.baphomet.ui.settings.SettingsScreen
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import kotlinx.coroutines.launch
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    /** Estado compartido inyectado en la UI para poder limpiar el foco desde la ventana. */
    private var browserState: BrowserState? = null

    /** Mapa de WebViews activos: se destruye en onDestroy para evitar fugas. */
    private var webViewRegistry = mutableMapOf<String, com.estalingradocorp.baphomet.ui.browser.ObservableWebView>()

    /**
     * Tocar fuera de la AddressBar (en cualquier punto de la ventana: WebView,
     * controles, fondos) mientras está en edición → quita foco y oculta el teclado.
     * Se hace a nivel de ventana porque el WebView consume sus propios eventos táctiles
     * y un pointerInput encima no los recibe.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN &&
            browserState?.addressEditing == true
        ) {
            val x = ev.x
            val y = ev.y
            val bounds = browserState?.addressBarBounds
            // Extendemos el área de detección verticalmente hacia abajo para permitir
            // interactuar con los "tiradores" (handles) del cursor y selección de Android,
            // que suelen dibujarse fuera de los límites físicos de la barra.
            val handleSlop = 60 * resources.displayMetrics.density
            val isInsideAddress = bounds?.let {
                x >= it.left && x <= it.right && y >= it.top && y <= (it.bottom + handleSlop)
            } ?: false
            val isInsideSuggestions = browserState?.addressSuggestionsBounds?.let {
                x >= it.left && x <= it.right && y >= it.top && y <= it.bottom
            } ?: false

            if (!isInsideAddress && !isInsideSuggestions) {
                browserState?.addressEditing = false
                currentFocus?.let { view ->
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.hideSoftInputFromWindow(view.windowToken, 0)
                    view.clearFocus()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Una sola estrategia de insets en todas las versiones de Android.
        enableEdgeToEdge()
        // Android 13+: sin este permiso la notificación del servicio de
        // reproducción no es visible (el servicio funciona igual).
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                100
            )
        }
        setContent {
            val state = remember { BrowserState().also { browserState = it } }
            val webViews = remember {
                mutableMapOf<String, ObservableWebView>().also { webViewRegistry = it }
            }
            val context = androidx.compose.ui.platform.LocalContext.current

            // Persistencia: cargar una vez
            androidx.compose.runtime.LaunchedEffect(Unit) {
                state.attachPersistence(
                    com.estalingradocorp.baphomet.core.data.PreferencesRepository(context.applicationContext)
                )
            }

            BackHandler(enabled = state.currentScreen != AppScreen.Browser) {
                state.currentScreen = AppScreen.Browser
            }

            BaphometTheme(darkTheme = when (state.themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Dark -> true
                ThemeMode.Light -> false
            }) {
                when (state.currentScreen) {
                    AppScreen.Browser -> BrowserScreen(state = state, webViews = webViews)
                    AppScreen.History -> HistoryScreen(state = state, onBack = {
                        state.currentScreen = AppScreen.Browser
                    })
                    AppScreen.Favorites -> FavoritesScreen(state = state, onBack = {
                        state.currentScreen = AppScreen.Browser
                    })
                    AppScreen.Settings -> SettingsScreen(state = state, onBack = {
                        state.currentScreen = AppScreen.Browser
                    })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val state = browserState
        if (state != null && state.currentScreen == AppScreen.Browser && !state.currentTab.isHome) {
            webViewRegistry[state.currentTabId]?.onResume()
        }
    }

    override fun onPause() {
        // No se pausan los WebViews: el audio/video debe continuar con la pantalla
        // apagada (MediaPlaybackService mantiene el proceso vivo, como Brave).
        android.webkit.CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onStop() {
        val state = browserState
        val hadPrivateTabs = state?.tabs?.any { it.isPrivate } == true
        com.estalingradocorp.baphomet.core.privacy.BiometricGate.reset()
        // Una pestaña privada nunca queda visible al volver desde segundo plano.
        if (state?.currentTab?.isPrivate == true) {
            val publicTab = state.tabs.firstOrNull { !it.isPrivate }
            if (publicTab != null) state.selectTab(publicTab.id) else state.newTab()
        }
        if (isFinishing && hadPrivateTabs) {
            android.webkit.WebStorage.getInstance().deleteAllData()
            android.webkit.CookieManager.getInstance().removeAllCookies {
                android.webkit.CookieManager.getInstance().flush()
            }
        }
        lifecycleScope.launch {
            if (isFinishing && state?.clearHistoryOnExit == true) {
                state.clearHistory()
            }
            state?.flushPersistence()
        }
        super.onStop()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            val activeId = browserState?.currentTabId
            val inactive = webViewRegistry.filterKeys { it != activeId }
            inactive.keys.forEach { webViewRegistry.remove(it) }
            inactive.values.forEach { webView ->
                try {
                    webView.onPause()
                    webView.stopLoading()
                    webView.destroy()
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onDestroy() {
        // Destruir todos los WebViews para no fugar View hierarchies ni contexts.
        webViewRegistry.values.forEach { webView ->
            try {
                webView.onPause()
                webView.stopLoading()
                webView.destroy()
            } catch (_: Exception) {
            }
        }
        webViewRegistry.clear()
        super.onDestroy()
    }
}
