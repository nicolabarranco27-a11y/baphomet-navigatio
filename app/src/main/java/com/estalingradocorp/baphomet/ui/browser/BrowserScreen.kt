package com.estalingradocorp.baphomet.ui.browser

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import android.app.Activity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.estalingradocorp.baphomet.ui.browser.components.AddressBar
import com.estalingradocorp.baphomet.ui.browser.components.AddressSuggestions
import com.estalingradocorp.baphomet.ui.browser.components.BrowserBottomControls
import com.estalingradocorp.baphomet.MediaPlaybackController
import com.estalingradocorp.baphomet.core.net.MobileUserAgent
import com.estalingradocorp.baphomet.core.privacy.AdBlockEngine
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.ui.browser.components.BrowserMenu
import com.estalingradocorp.baphomet.ui.browser.components.DownloadsSheet
import com.estalingradocorp.baphomet.ui.browser.components.ErrorState
import com.estalingradocorp.baphomet.ui.browser.components.ShieldButton
import com.estalingradocorp.baphomet.ui.browser.components.ShieldToast
import com.estalingradocorp.baphomet.ui.browser.components.TabsSheet
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.ui.home.HomeScreen

private const val SCROLL_THRESHOLD_DP = 16
private const val MAX_CACHED_WEBVIEWS = 4
private const val CHROME_LAYOUT_SUPPRESSION_MS = 350L

/**
 * User-Agent de Chrome móvil real.
 *
 * Se parte del UA real del dispositivo y se le quitan los tokens propios del
 * WebView ("wv" y "Version/4.0"): con ellos YouTube sirve su layout de app
 * (reproductor mini letterboxed) y puede bloquear la reproducción.
 */
private fun buildMobileUserAgent(context: Context): String {
    val default = try {
        android.webkit.WebSettings.getDefaultUserAgent(context)
    } catch (_: Throwable) {
        ""
    }
    return com.estalingradocorp.baphomet.core.net.MobileUserAgent.build(default)
}

/**
 * Escucha de eventos multimedia de la página: informa por el puente si hay
 * video/audio reproduciéndose. Se inyecta al terminar cada carga y en cada
 * navegación interna (YouTube navega como SPA sin recargar la página).
 */
private const val MEDIA_HOOK_JS =
    "(function(){" +
        "if(window.__baphometMedia)return;window.__baphometMedia=true;" +
        "function report(){var playing=false;try{" +
        "var els=document.querySelectorAll('video,audio');" +
        "for(var i=0;i<els.length;i++){var el=els[i];" +
        "if(!el.paused&&!el.ended){playing=true;break;}}" +
        "}catch(e){}" +
        "try{window.BaphometMedia&&window.BaphometMedia.setPlaying(playing);}catch(e){}}" +
        "['playing','pause','ended','emptied','abort'].forEach(function(ev){" +
        "document.addEventListener(ev,report,true);});" +
        "report();" +
        "})();"

/**
 * CSS que devuelve el reproductor de YouTube (sitio móvil, `mweb`) a 16:9.
 *
 * YouTube dimensiona la caja del reproductor con
 * `padding-bottom: calc(56.25% - 96px)` dentro de la media query
 * `@media (max-width:930px) and (orientation:landscape)`, pensada para que en
 * horizontal el vídeo entre en la altura de la pantalla. En el WebView esa
 * media query también se cumple en vertical, así que el reproductor queda con
 * `432 * 0,5625 - 96 = 147 px` de alto en vez de `243 px` (16:9): el vídeo se
 * ve aplastado.
 *
 * Se sobrescribe el alto de la caja (`aspect-ratio:16/9`) en lugar de tocar el
 * vídeo, para no romper el modo a pantalla completa.
 */
private const val YOUTUBE_PLAYER_FIX_CSS_PORTRAIT =
    ".player-container .player-size," +
        "ytm-watch .player-size," +
        ".player-placeholder-wrapper .player-size{" +
        "padding-bottom:0!important;" +
        "height:auto!important;" +
        "min-height:0!important;" +
        "max-height:none!important;" +
        "aspect-ratio:16/9!important}"

/**
 * En horizontal el reproductor se ajusta a la altura de la pantalla (menos la
 * barra de 48 px de YouTube) manteniendo 16:9 y centrado, sin depender de las
 * media queries de YouTube (que en el WebView pueden no reflejar la
 * orientación real).
 */
private const val YOUTUBE_PLAYER_FIX_CSS_LANDSCAPE =
    ".player-container .player-size," +
        "ytm-watch .player-size{" +
        "padding-bottom:0!important;" +
        "height:auto!important;" +
        "min-height:0!important;" +
        "max-height:none!important;" +
        "aspect-ratio:16/9!important;" +
        "width:min(100%,calc((100vh - 48px) * 16 / 9))!important;" +
        "margin-left:auto!important;" +
        "margin-right:auto!important}"

/**
 * Script que inyecta el CSS de corrección del reproductor en las páginas de
 * YouTube.
 *
 * - Solo actúa en `youtube.com` / `youtube-nocookie.com`.
 * - La regla depende de la orientación **real** del dispositivo, no de la que
 *   declara la página: el WebView puede anunciar "landscape" estando en
 *   vertical (y al revés), y de eso depende el tamaño del reproductor.
 * - Es idempotente: reutiliza la misma etiqueta `<style>` y solo reescribe su
 *   contenido cuando cambia, de modo que se puede volver a llamar al rotar.
 */
private fun youtubePlayerFixJs(context: Context): String {
    val portrait = context.resources.configuration.orientation ==
        android.content.res.Configuration.ORIENTATION_PORTRAIT
    val css = if (portrait) {
        YOUTUBE_PLAYER_FIX_CSS_PORTRAIT
    } else {
        YOUTUBE_PLAYER_FIX_CSS_LANDSCAPE
    }
    return "(function(){try{" +
        "if(!/(^|\\.)(youtube\\.com|youtube-nocookie\\.com)$/i.test(location.hostname))return;" +
        "var css='" + css + "';" +
        "if(!window.__baphometYtFix){window.__baphometYtFix=function(css){" +
        "var st=document.getElementById('baphomet-yt-player-fix');" +
        "if(!st){st=document.createElement('style');" +
        "st.id='baphomet-yt-player-fix';" +
        "(document.head||document.documentElement).appendChild(st);}" +
        "if(st.textContent!==css){st.textContent=css;}" +
        "};}" +
        "window.__baphometYtFix(css);" +
        "}catch(e){}})();"
}

private suspend fun removeAllWebCookies(): Boolean =
    kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
        android.webkit.CookieManager.getInstance().removeAllCookies { removed ->
            android.webkit.CookieManager.getInstance().flush()
            continuation.resumeWith(Result.success(removed))
        }
    }

private fun isExternalUrl(url: String): Boolean = Regex(
    "^(mailto|tel|sms|geo|market|intent|youtube):",
    RegexOption.IGNORE_CASE
).containsMatchIn(url)

/**
 * Ajusta los Client Hints para que el sitio vea a Chrome y no a
 * "Android WebView".
 *
 * Por defecto el WebView se anuncia como "Android WebView" en las cabeceras
 * `Sec-CH-UA`, y hay sitios que sirven una variante degradada por eso. Con
 * estos metadatos se anuncia como Chrome, con la misma versión mayor que
 * declara el User-Agent.
 *
 * No se tocan `model` ni `platformVersion`: el sitio solo necesita saber que
 * el motor es Chrome.
 */
private fun applyChromeClientHints(settings: android.webkit.WebSettings) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
    val majorVersion = MobileUserAgent.chromeMajorVersion(settings.userAgentString) ?: return
    val webViewVersion = android.webkit.WebView.getCurrentWebViewPackage()?.versionName
    val brands = MobileUserAgent.clientHintBrands(majorVersion, webViewVersion)
    val metadata = UserAgentMetadata.Builder()
        .setBrandVersionList(
            brands.map { brand ->
                UserAgentMetadata.BrandVersion.Builder()
                    .setBrand(brand.brand)
                    .setMajorVersion(brand.majorVersion)
                    .setFullVersion(brand.fullVersion)
                    .build()
            }
        )
        .setFullVersion(MobileUserAgent.clientHintFullVersion(majorVersion, webViewVersion))
        .setMobile(true)
        .setPlatform("Android")
        .build()
    WebSettingsCompat.setUserAgentMetadata(settings, metadata)
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    try {
        val intent = if (url.startsWith("intent:", ignoreCase = true)) {
            android.content.Intent.parseUri(url, android.content.Intent.URI_INTENT_SCHEME)
        } else {
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        }.apply {
            addCategory(android.content.Intent.CATEGORY_BROWSABLE)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        android.widget.Toast.makeText(
            context,
            R.string.external_app_unavailable,
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    state: BrowserState,
    webViews: MutableMap<String, ObservableWebView>
) {
    val tab = state.currentTab
    var chromeVisible by remember { mutableStateOf(true) }
    var showTabs by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var shieldToast by remember { mutableStateOf<Boolean?>(null) }
    var purgeToastVisible by remember { mutableStateOf(false) }

    var topBarHeightMeasured by remember { mutableStateOf(BaphometDimens.AddressBarHeight) }
    var bottomBarHeightMeasured by remember { mutableStateOf(BaphometDimens.TouchTargetMin) }

    val density = androidx.compose.ui.platform.LocalDensity.current

    var customView by remember { mutableStateOf<android.view.View?>(null) }
    var customViewCallback by remember { mutableStateOf<android.webkit.WebChromeClient.CustomViewCallback?>(null) }
    var fullscreenOwnerId by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current

    fun exitFullscreen() {
        val view = customView
        val callback = customViewCallback
        customView = null
        customViewCallback = null
        fullscreenOwnerId = null
        (view?.parent as? android.view.ViewGroup)?.removeView(view)
        callback?.onCustomViewHidden()
        (context as? Activity)?.let { activity ->
            WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val webView = remember(tab.id, tab.rendererVersion) {
        webViews.getOrPut(tab.id) {
            ObservableWebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                // User-Agent de Chrome móvil real: evita que los sitios (YouTube)
                // sirvan su layout de escritorio o de WebView.
                settings.userAgentString = buildMobileUserAgent(context)
                // Client Hints: anunciar Chrome y no "Android WebView".
                applyChromeClientHints(settings)
                // Configuración equivalente a Chrome para Android (docs oficiales):
                // - useWideViewPort: honra el viewport meta (width=device-width)
                // - loadWithOverviewMode: ajuste inicial al ancho
                // - NORMAL: sin auto-escalado de texto por fabricante.
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.layoutAlgorithm = android.webkit.WebSettings.LayoutAlgorithm.NORMAL
                // Sin zoom del navegador: las páginas usan su viewport declarado.
                settings.textZoom = 100
                settings.setSupportZoom(false)
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                settings.mediaPlaybackRequiresUserGesture = false
                // Ventanas emergentes: login de Google, YouTube y enlaces target=_blank
                settings.setSupportMultipleWindows(true)
                settings.javaScriptCanOpenWindowsAutomatically = true

                // Cookies de terceros: necesarias para sesiones de Google/YouTube.
                // En pestañas privadas se mantienen deshabilitadas.
                android.webkit.CookieManager.getInstance()
                    .setAcceptThirdPartyCookies(this, !tab.isPrivate)

                var scrollAccumulator = 0
                var scrollDirection = 0
                var lastChromeLayoutChange = 0L
                onScrollDelta = scroll@{ delta ->
                    if (state.currentTabId != tab.id || customView != null) return@scroll
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastChromeLayoutChange < CHROME_LAYOUT_SUPPRESSION_MS) return@scroll
                    val direction = when {
                        delta > 0 -> 1
                        delta < 0 -> -1
                        else -> return@scroll
                    }
                    if (direction != scrollDirection) {
                        scrollDirection = direction
                        scrollAccumulator = 0
                    }
                    scrollAccumulator += delta
                    val threshold = with(density) { SCROLL_THRESHOLD_DP.dp.toPx() }
                    when {
                        scrollAccumulator > threshold && chromeVisible -> {
                            lastChromeLayoutChange = now
                            chromeVisible = false
                            scrollAccumulator = 0
                        }
                        scrollAccumulator < -threshold && !chromeVisible -> {
                            lastChromeLayoutChange = now
                            chromeVisible = true
                            scrollAccumulator = 0
                        }
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(
                        view: android.webkit.WebView?,
                        url: String?,
                        favicon: android.graphics.Bitmap?
                    ) {
                        tab.isLoading = true
                        tab.hasError = false
                        url?.let { tab.url = it }
                        tab.updateNavState(view)
                    }

                    override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                        tab.isLoading = false
                        tab.title = view?.title.orEmpty()
                        url?.let { state.addHistory(tab.title, it, tab.isPrivate) }
                        tab.updateNavState(view)
                        view?.evaluateJavascript(MEDIA_HOOK_JS, null)
                        // Reproductor de YouTube a 16:9 (el WebView se hace pasar
                        // por horizontal y YouTube encoge el vídeo a 147 px).
                        view?.evaluateJavascript(youtubePlayerFixJs(context), null)
                    }

                    override fun doUpdateVisitedHistory(
                        view: android.webkit.WebView?,
                        url: String?,
                        isReload: Boolean
                    ) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        // YouTube navega como SPA: no siempre hay onPageStarted/Finished.
                        url?.let {
                            if (tab.url != it) {
                                tab.url = it
                                state.persistTabs()
                            }
                        }
                        tab.title = view?.title.orEmpty()
                        tab.updateNavState(view)
                        view?.evaluateJavascript(MEDIA_HOOK_JS, null)
                        // YouTube navega como SPA: el reproductor puede recrearse
                        // en cada ruta, así que se reinyecta la corrección.
                        view?.evaluateJavascript(youtubePlayerFixJs(context), null)
                    }

                    override fun onRenderProcessGone(
                        view: android.webkit.WebView?,
                        detail: android.webkit.RenderProcessGoneDetail?
                    ): Boolean {
                        // Recuperación ante OOM del renderer, frecuente en gama baja.
                        if (fullscreenOwnerId == tab.id) exitFullscreen()
                        webViews.remove(tab.id)
                        tab.isLoading = false
                        tab.hasError = false
                        tab.onRendererGone()
                        view?.destroy()
                        return true
                    }

                    override fun onReceivedError(
                        view: android.webkit.WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            tab.isLoading = false
                            tab.hasError = true
                        }
                    }

                    override fun shouldInterceptRequest(
                        view: android.webkit.WebView?,
                        request: WebResourceRequest?
                    ): android.webkit.WebResourceResponse? {
                        val req = request ?: return null
                        // Nunca bloqueamos la navegación del frame principal.
                        if (req.isForMainFrame) return null
                        val url = req.url?.toString() ?: return null
                        val blockedType = if (state.isAdBlockEnabled) AdBlockEngine.classify(url) else null
                        if (blockedType == null) return null
                        state.recordBlocked(ad = blockedType == AdBlockEngine.DomainType.AD)
                        val res = AdBlockEngine.blockedResource(url)
                        return android.webkit.WebResourceResponse(
                            res.mimeType,
                            res.encoding,
                            java.io.ByteArrayInputStream(res.body)
                        )
                    }

                    override fun shouldOverrideUrlLoading(
                        view: android.webkit.WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val req = request ?: return false
                        if (!req.isForMainFrame) return false
                        val url = req.url?.toString() ?: return false
                        if (isExternalUrl(url)) {
                            openExternalUrl(view?.context ?: context, url)
                            return true
                        }
                        if (state.httpsOnly && url.startsWith("http://")) {
                            view?.loadUrl(url.replaceFirst("http://", "https://"))
                            return true
                        }
                        state.addressEditing = false
                        return false
                    }
                }

                setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                    try {
                        val uri = android.net.Uri.parse(url)
                        // Respeta Content-Disposition y luego elimina caracteres inválidos.
                        val rawName = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType)
                        val fileName = rawName
                            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
                            .trim()
                            .ifBlank { "download" }
                        val request = android.app.DownloadManager.Request(uri).apply {
                            setTitle(fileName)
                            setDescription(url)
                            setMimeType(mimeType)
                            addRequestHeader("User-Agent", userAgent.orEmpty().ifBlank { settings.userAgentString })
                            android.webkit.CookieManager.getInstance().getCookie(url)
                                ?.takeIf { it.isNotBlank() }
                                ?.let { addRequestHeader("Cookie", it) }
                            setNotificationVisibility(
                                android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                            )
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                setDestinationInExternalPublicDir(
                                    android.os.Environment.DIRECTORY_DOWNLOADS,
                                    fileName
                                )
                            } else {
                                // Android 8/9: no requiere WRITE_EXTERNAL_STORAGE.
                                setDestinationInExternalFilesDir(
                                    context,
                                    android.os.Environment.DIRECTORY_DOWNLOADS,
                                    fileName
                                )
                            }
                            setAllowedOverMetered(true)
                            setAllowedOverRoaming(true)
                        }
                        val dm = context.getSystemService(android.app.DownloadManager::class.java)
                            ?: error("DownloadManager no disponible")
                        dm.enqueue(request)
                        // Solo se registra una descarga realmente aceptada por el sistema.
                        state.addDownload(url, fileName, tab.isPrivate)
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            R.string.download_failed,
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                webChromeClient = object : android.webkit.WebChromeClient() {
                    // Cuenta nueva (ventana emergente) → se abre como pestaña nueva.
                    override fun onCreateWindow(
                        view: android.webkit.WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: android.os.Message?
                    ): Boolean {
                        val transport = resultMsg?.obj as? android.webkit.WebView.WebViewTransport
                            ?: return false
                        val bridge = ObservableWebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            // Client Hints: anunciar Chrome y no "Android WebView".
                            applyChromeClientHints(settings)
                            android.webkit.CookieManager.getInstance()
                                .setAcceptThirdPartyCookies(this, !tab.isPrivate)
                        }
                        var opened = false
                        fun openTab(url: String?) {
                            if (opened || url.isNullOrBlank() || url == "about:blank") return
                            opened = true
                            state.newTab(private = tab.isPrivate)
                            state.navigate(url)
                            // El puente no vive en el mapa de pestañas: siempre se destruye.
                            bridge.post {
                                bridge.stopLoading()
                                bridge.destroy()
                            }
                        }
                        bridge.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                v: android.webkit.WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                if (request?.isForMainFrame != true) return false
                                val url = request.url?.toString() ?: return false
                                if (opened) return true
                                openTab(url)
                                return opened
                            }

                            override fun onPageStarted(
                                view: android.webkit.WebView?,
                                url: String?,
                                favicon: android.graphics.Bitmap?
                            ) {
                                openTab(url)
                            }
                        }
                        // Evita fugas si el popup queda en about:blank y nunca navega.
                        bridge.postDelayed({
                            if (!opened) {
                                bridge.stopLoading()
                                bridge.destroy()
                            }
                        }, 12_000L)
                        transport.webView = bridge
                        resultMsg.sendToTarget()
                        return true
                    }

                    override fun onProgressChanged(view: android.webkit.WebView?, newProgress: Int) {
                        tab.progress = newProgress / 100f
                    }

                    override fun onReceivedIcon(view: android.webkit.WebView?, icon: android.graphics.Bitmap?) {
                        tab.favicon = icon
                    }

                    override fun onShowCustomView(view: android.view.View?, callback: android.webkit.WebChromeClient.CustomViewCallback?) {
                        if (view == null || state.currentTabId != tab.id) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        if (customView != null) exitFullscreen()
                        customView = view
                        customViewCallback = callback
                        fullscreenOwnerId = tab.id
                        showMenu = false
                        showTabs = false
                        state.showDownloads = false
                        shieldToast = null
                        purgeToastVisible = false

                        // No se fuerza landscape: Shorts y videos verticales conservan su formato.
                        (context as? Activity)?.let { activity ->
                            val window = activity.window
                            val controller = WindowCompat.getInsetsController(window, window.decorView)
                            controller.hide(WindowInsetsCompat.Type.systemBars())
                            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        }
                    }

                    override fun onHideCustomView() {
                        // Un callback tardío de otra pestaña no cierra el video activo.
                        if (fullscreenOwnerId == tab.id) exitFullscreen()
                    }
                }
            }
        }
    }

    // Purga rápida completa: caché + DOM Storage + cookies; éxito solo si se confirmó.
    LaunchedEffect(state.purgeTrigger) {
        if (state.purgeTrigger > 0L) {
            webViews.values.forEach { it.clearCache(true) }
            android.webkit.WebStorage.getInstance().deleteAllData()
            if (removeAllWebCookies()) {
                purgeToastVisible = true
                kotlinx.coroutines.delay(1500L)
                purgeToastVisible = false
            }
        }
    }

    // Al cerrar la última pestaña privada no quedan identificadores web en disco.
    LaunchedEffect(state.privateSessionClosedTrigger) {
        if (state.privateSessionClosedTrigger > 0L) {
            android.webkit.WebStorage.getInstance().deleteAllData()
            removeAllWebCookies()
        }
    }

    // Solo la pestaña visible puede reproducir; las demás quedan pausadas.
    LaunchedEffect(tab.id, tab.isHome, tab.rendererVersion) {
        if (fullscreenOwnerId != null && fullscreenOwnerId != tab.id) exitFullscreen()
        chromeVisible = true
        tab.updateNavState(webView)
        webViews.forEach { (id, view) ->
            if (id != tab.id) view.onPause()
        }
        if (tab.isHome) webView.onPause() else webView.onResume()
    }

    // Servicio en primer plano: solo vive mientras la página reporta
    // reproducción real (MediaPlaybackController). Al volver al Inicio no hay
    // contenido web sonando, así que se corta de una.
    LaunchedEffect(tab.isHome) {
        if (tab.isHome) {
            MediaPlaybackController.stopNow(context)
        }
    }

    // La notificación "Detener" debe pausar el contenido de todas las pestañas;
    // si solo se detuviera el servicio, la página avisaría "reproduciendo" otra vez.
    DisposableEffect(Unit) {
        MediaPlaybackController.pauseMedia = {
            val script = "document.querySelectorAll('video,audio')" +
                ".forEach(function(v){try{v.pause()}catch(e){}});"
            webViews.values.forEach { it.evaluateJavascript(script, null) }
        }
        onDispose {
            MediaPlaybackController.pauseMedia = null
            MediaPlaybackController.pauseAll()
            MediaPlaybackController.stopNow(context)
        }
    }

    // Carga cuando cambia la URL destino; post evita medir con tamaño inicial cero.
    LaunchedEffect(state.reloadTrigger, tab.id, tab.rendererVersion) {
        webView.post {
            val target = tab.url
            if (isExternalUrl(target)) {
                openExternalUrl(context, target)
                tab.url = ""
                state.persistTabs()
            } else if (target.isNotBlank() && webView.url != target) {
                webView.loadUrl(target)
            }
        }
    }

    // Al rotar cambia la regla de YouTube que manda (16:9 en vertical, alto de
    // pantalla en horizontal): se reinyecta la corrección del reproductor.
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration.orientation, tab.id, tab.rendererVersion) {
        if (!tab.isHome) {
            webView.evaluateJavascript(youtubePlayerFixJs(context), null)
        }
    }

    // El escudo solo afecta peticiones futuras: recargar hace visible el cambio.
    var lastHandledAdBlockVersion by remember { mutableStateOf(state.adBlockVersion) }
    LaunchedEffect(state.adBlockVersion) {
        if (state.adBlockVersion != lastHandledAdBlockVersion &&
            !tab.isHome && customView == null
        ) {
            webView.post { webView.reload() }
        }
        lastHandledAdBlockVersion = state.adBlockVersion
    }

    fun goHome() {
        if (customView != null) exitFullscreen()
        webView.stopLoading()
        webView.onPause()
        tab.url = ""
        tab.isLoading = false
        tab.progress = 0f
        tab.hasError = false
        tab.updateNavState(webView)
        state.persistTabs()
    }

    // Manejo unificado del Back del sistema
    val focusManager = LocalFocusManager.current
    BackHandler(enabled = customView != null || state.addressEditing || tab.canGoBack || !tab.isHome) {
        if (customView != null) {
            exitFullscreen()
        } else if (state.addressEditing) {
            state.addressEditing = false
            focusManager.clearFocus()
        } else if (tab.canGoBack) {
            webView.goBack()
            tab.updateNavState(webView)
        } else if (!tab.isHome) {
            goHome()
        }
    }

    val topBarOffset by animateDpAsState(
        targetValue = if (chromeVisible && customView == null) 0.dp else -topBarHeightMeasured,
        animationSpec = tween(durationMillis = 300),
        label = "TopBarOffset"
    )
    val bottomBarOffset by animateDpAsState(
        targetValue = if (chromeVisible && customView == null) 0.dp else bottomBarHeightMeasured,
        animationSpec = tween(durationMillis = 300),
        label = "BottomBarOffset"
    )

    // Insets reales del sistema (sin IME): el teclado se superpone a la página y
    // nunca la redimensiona (redimensionarla generaba el "borde negro" al buscar).
    val topBarInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomBarInsets = WindowInsets.systemBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    // Fondo del chrome: translúcido para que la página siga viéndose detrás.
    val chromeScrim = (if (tab.isPrivate)
        com.estalingradocorp.baphomet.core.theme.BaphometPrivateSurface
    else
        MaterialTheme.colorScheme.background).copy(alpha = 0.92f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Contenido principal a PANTALLA COMPLETA (edge-to-edge): la página usa
        // el 100% del display, también bajo las barras del sistema y bajo el
        // chrome del navegador. El chrome es un overlay flotante, no recorta.
        Box(modifier = Modifier.fillMaxSize()) {
            if (tab.isHome) {
                HomeScreen(
                    isPrivate = tab.isPrivate,
                    state = state
                )
            } else {
                // factory no se vuelve a ejecutar sola al cambiar de pestaña.
                // La key garantiza que la vista visible y los controles usen el mismo WebView.
                key(tab.id, tab.rendererVersion) {
                    AndroidView(
                        factory = { webView },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (tab.hasError) {
                ErrorState(
                    onRetry = {
                        val retryUrl = tab.url
                        tab.hasError = false
                        if (webView.url.isNullOrBlank() && retryUrl.isNotBlank()) {
                            webView.loadUrl(retryUrl)
                        } else {
                            webView.reload()
                        }
                    },
                    onGoHistory = { state.currentScreen = AppScreen.History }
                )
            }
        }

        // Barra superior compacta: overlay translúcido que se oculta al hacer
        // scroll. Solo ocupa lo mínimo: barra de estado + píldora de 44dp.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .offset(y = topBarOffset)
                .onGloballyPositioned { coords ->
                    topBarHeightMeasured = with(density) { coords.size.height.toDp() }
                }
                .zIndex(1f)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(chromeScrim)
                        .windowInsetsPadding(topBarInsets)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        AddressBar(
                            state = state,
                            tab = tab,
                            onNextTab = { state.nextTab() },
                            onPrevTab = { state.prevTab() },
                            onOpenTabs = { showTabs = true }
                        )
                    }
                    ShieldButton(state = state, onToggled = { shieldToast = it })
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.action_menu),
                            tint = com.estalingradocorp.baphomet.core.theme.BaphometNeutralIcon
                        )
                    }
                }

                // Progreso y sugerencias son overlays: no cambian el viewport del video.
                if (tab.isLoading) {
                    LinearProgressIndicator(
                        progress = { tab.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(com.estalingradocorp.baphomet.core.theme.BaphometDimens.ProgressBarHeight)
                    )
                }

                if (state.addressEditing) {
                    AddressSuggestions(
                        state = state,
                        onSelect = { url ->
                            state.navigate(url)
                            focusManager.clearFocus()
                        }
                    )
                }
            }
        }

        // Barra inferior compacta: píldora flotante centrada sobre la página.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset(y = bottomBarOffset)
                .onGloballyPositioned { coords ->
                    bottomBarHeightMeasured = with(density) { coords.size.height.toDp() }
                }
                .zIndex(1f),
            contentAlignment = Alignment.BottomCenter
        ) {
            androidx.compose.material3.Surface(
                modifier = Modifier
                    .windowInsetsPadding(bottomBarInsets)
                    .padding(bottom = 8.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
                color = chromeScrim,
                // Sin esto el Surface con color personalizado no resuelve el
                // color de contenido y los iconos se pintan sobre el fondo.
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp
            ) {
                BrowserBottomControls(
                    state = state,
                    webView = webView,
                    onHome = { goHome() },
                    onOpenTabs = { showTabs = true }
                )
            }
        }

        // Overlay de pantalla completa: se dibuja ENCIMA del layout principal.
        // Captura local: onHideCustomView puede ponerlo en null entre el chequeo
        // y el factory del AndroidView (race que provocaba NPE con customView!!).
        val fullscreenView = customView
        if (fullscreenView != null) {
            key(fullscreenView) {
                AndroidView(
                    factory = {
                        (fullscreenView.parent as? android.view.ViewGroup)?.removeView(fullscreenView)
                        fullscreenView
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .zIndex(4f)
                )
            }
        }

        // Overlays ligeros (toast / menú) sobre toda la app, encima de la Column
        if (customView == null) {
            BrowserMenu(
                expanded = showMenu,
                state = state,
                webView = webView,
                onDismiss = { showMenu = false }
            )
        }

        ShieldToast(
            isActive = shieldToast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomBarHeightMeasured)
                .zIndex(3f)
        )

        androidx.compose.animation.AnimatedVisibility(
            visible = purgeToastVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomBarHeightMeasured)
                .zIndex(3f),
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut()
        ) {
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(BaphometDimens.CornerMedium),
                color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                androidx.compose.material3.Text(
                    text = stringResource(R.string.home_purged),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(
                        horizontal = BaphometDimens.SpaceL,
                        vertical = BaphometDimens.SpaceM
                    )
                )
            }
        }

        LaunchedEffect(shieldToast) {
            if (shieldToast != null) {
                kotlinx.coroutines.delay(1500L)
                shieldToast = null
            }
        }
    }

    if (showTabs && customView == null) {
        TabsSheet(
            state = state,
            onDismiss = { showTabs = false }
        )
    }

    if (state.showDownloads && customView == null) {
        DownloadsSheet(
            state = state,
            onDismiss = { state.showDownloads = false }
        )
    }

    // Limpieza de pestañas cerradas + LRU: como máximo 4 WebViews nativos en RAM.
    // Las pestañas conservan su URL en disco y se recrean al volver a abrirlas.
    val liveTabIds = state.tabs.map { it.id }.toSet()
    LaunchedEffect(liveTabIds, tab.id) {
        val stale = webViews.filterKeys { it !in liveTabIds }
        stale.keys.forEach { id -> webViews.remove(id) }
        stale.values.forEach { staleWebView ->
            try {
                staleWebView.onPause()
                staleWebView.stopLoading()
                staleWebView.destroy()
            } catch (_: Exception) {
            }
        }

        // La pestaña activa queda al final del LinkedHashMap (más reciente).
        webViews.remove(tab.id)?.let { webViews[tab.id] = it }
        while (webViews.size > MAX_CACHED_WEBVIEWS) {
            val evictId = webViews.keys.firstOrNull { it != tab.id } ?: break
            val evicted = webViews.remove(evictId) ?: break
            try {
                evicted.onPause()
                evicted.stopLoading()
                evicted.destroy()
            } catch (_: Exception) {
            }
        }

        // Si se cerró la pestaña que reproducía, re-sincroniza el estado real
        // para que la notificación no quede colgada sin contenido sonando.
        if (stale.isNotEmpty()) {
            val resync = "window.__baphometMedia&&(function(){var p=false;" +
                "document.querySelectorAll('video,audio').forEach(function(v){" +
                "if(!v.paused&&!v.ended)p=true});" +
                "try{window.BaphometMedia.setPlaying(p)}catch(e){}})();"
            webViews.values.forEach { it.evaluateJavascript(resync, null) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (customView != null) exitFullscreen()
            webViews.values.forEach { it.onPause() }
        }
    }
}
