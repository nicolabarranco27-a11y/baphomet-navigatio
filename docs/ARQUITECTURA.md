# Arquitectura técnica

Documento de referencia para|Fee desarrollo. Describe cómo está construido el navegador, por qué cada pieza existe y dónde tocar para cambiar el comportamiento.

---

## 1. Vista general

```text
┌──────────────────────────────────────────────────────────────┐
│ MainActivity (FragmentActivity + Hilt)                        │
│  ├─ enableEdgeToEdge()                                        │
│  ├─ registro de WebViews (Map<tabId, ObservableWebView>)       │
│  ├─ dispatchTouchEvent: cerrar foco del buscador al tocar fuera│
│  ├─ onStop: flush de persistencia + ocultar pestaña privada   │
│  └─ onTrimMemory: destruir WebViews inactivos (LRU)            │
└───────────────┬──────────────────────────────────────────────┘
                │ setContent { BaphometTheme { ... } }
                ▼
┌──────────────────────────────────────────────────────────────┐
│ BrowserScreen (Compose)                                       │
│  ├─ Box raíz fillMaxSize (edge-to-edge)                       │
│  │   ├─ contenido: HomeScreen  |  AndroidView(WebView)       │
│  │   ├─ barra superior: overlay flotante (píldora 44 dp)      │
│  │   ├─ barra inferior: overlay flotante (píldora)            │
│  │   ├─ fullscreen customView (zIndex 4f)                     │
│  │   └─ menú / sheets / toasts                                │
│  └─ efectos: carga de URL, reload de Escudo, LRU, purga      │
└──────────────────────────────────────────────────────────────┘
                │
                ▼
┌──────────────────────────────────────────────────────────────┐
│ BrowserState (estado central, Compose State)                  │
│  pestañas · historial · favoritos · descargas · ajustes        │
│  quickLinks · dirtyData/StoredData · rendererVersion          │
│  adBlockVersion · addressEditing · themeMode                   │
└───────────────┬──────────────────────────────────────────────┘
                ▼
┌──────────────────────────────────────────────────────────────┐
│ PreferencesRepository (DataStore Preferences + JSON)          │
│  saveSession() atómico · load por categoría                    │
│  escrituras en Dispatchers.IO · snapshots inmutables           │
└──────────────────────────────────────────────────────────────┘
```

---

## 2. Módulos y archivos

### Raíz del paquete
| Archivo | Responsabilidad |
|---|---|
| `MainActivity.kt` | Ciclo de vida, edge-to-edge, registro de WebViews, flush de persistencia, toque fuera del buscador |
| `BaphometApp.kt` | `Application` de Hilt |
| `MediaPlaybackService.kt` | Servicio en primer plano tipo `mediaPlayback` con notificación minimalista |
| `MediaPlaybackController.kt` | Decide si el servicio vive; antidebounce; coordina pausa real |
| `MediaBridge.kt` | `@JavascriptInterface` que recibe el estado de reproducción de la página |

### `core/`
| Archivo | Responsabilidad |
|---|---|
| `core/net/MobileUserAgent.kt` | Construye el UA de Chrome móvil a partir del UA real del dispositivo |
| `core/data/PreferencesRepository.kt` | Persistencia: sesión, historial, favoritos, descargas, ajustes, accesos |
| `core/privacy/AdBlockEngine.kt` | Listas de dominios de ads/trackers + clasificación por URL |
| `core/privacy/BiometricGate.kt` | Gate biométrico *fail-closed* |
| `core/theme/Theme.kt`, `Dimens.kt`, `Color.kt`, `Type.kt` | Tokens visuales |

### `ui/`
| Carpeta | Contenido |
|---|---|
| `ui/browser/` | `BrowserScreen.kt` (orquestación), `BrowserState.kt` (estado), `ObservableWebView.kt` (WebView + visibilidad + puente) |
| `ui/browser/components/` | `AddressBar`, `BrowserBottomControls`, `BrowserMenu`, `TabsSheet`, `DownloadsSheet`, `ErrorState`, `Shield`, `AddressSuggestions` |
| `ui/home/` | Pantalla de inicio con accesos directos editables y panel de privacidad |
| `ui/history/`, `ui/favorites/`, `ui/settings/` | Pantallas auxiliares |

---

## 3. Ciclo de vida del WebView

### 3.1 Creación e identidad

Cada pestaña tiene su propio `WebView`. La clave de Compose:

```kotlin
key(tab.id, tab.rendererVersion) {
    AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
}
```

Sin `key`, Compose puede conservar la vista de otra pestaña y mostrar un WebView distinto del que controlling los controles. `rendererVersion` se incrementa cuando el renderer muere, forzando la recreación.

### 3.2 LRU (máximo 4 WebViews vivos)

En `BrowserScreen` hay un `LaunchedEffect` que:

1. Destruye los WebViews de pestañas que ya no existen.
2. Mueve la pestaña activa al final del `LinkedHashMap` (más reciente).
3. Mientras haya más de 4, destruye el más antiguo que no sea la pestaña activa.
4. Re-sincroniza el estado de reproducción si se cerró una pestaña (para que la notificación no quede colgada).

Destrucción segura: `onPause()` → `stopLoading()` → `destroy()`, siempre dentro de `try/catch`.

### 3.3 Recuperación ante OOM

```kotlin
override fun onRenderProcessGone(view, detail): Boolean {
    webViews.remove(tab.id)
    tab.onRendererGone()   // incrementa rendererVersion
    view?.destroy()
    return true
}
```

### 3.4 Visibilidad y reproducción

`ObservableWebView.onWindowVisibilityChanged` es el punto clave de la reproducción en segundo plano:

```kotlin
override fun onWindowVisibilityChanged(visibility: Int) {
    if (MediaPlaybackController.mediaActive) {
        super.onWindowVisibilityChanged(View.VISIBLE)  // la página cree que sigue visible
    } else {
        super.onWindowVisibilityChanged(visibility)
    }
}
```

**Por qué:** Chromium traduce la visibilidad de ventana a `document.visibilityState`. Con la pantalla apagada la página pasa a `hidden` y **YouTube (y cualquier sitio con la Page Visibility API) pausa el video**. Forzando `VISIBLE` mientras hay reproducción, el contenido sigue sonando.

Fuera de una reproducción, la visibilidad real se respeta: no se gasta CPU con una página "visible" en segundo plano.

### 3.5 Pausas y reanudaciones

- Se llama `onPause()` a los WebViews de pestañas **no activas** (solo una reproduce).
- `MainActivity.onPause()` **no** pausa el WebView activo (si lo hiciera, se cortaría el audio).
- `MainActivity.onStop()` tampoco lo pausa; solo hace flush de persistencia y oculta la pestaña privada.
- `onTrimMemory` destruye WebViews inactivos cuando el sistema avisa de presión de memoria.

---

## 4. Layout y render

### 4.1 Edge-to-edge real

```kotlin
Box(Modifier.fillMaxSize()) {              // raíz: 100% del display
    Box(Modifier.fillMaxSize()) {          // contenido: 100% del display
        AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
    }
    // overlays: barra superior, barra inferior, menú, fullscreen
}
```

El contenido **no** lleva `windowInsetsPadding` ni padding por las barras del navegador. Las barras son overlays:

- Superior: `Row` con fondo translúcido, `windowInsetsPadding(only(Top + Horizontal))`, píldora de dirección de 44 dp + Escudo + menú.
- Inferior: `Surface` con forma de píldora (radio 26 dp), `windowInsetsPadding(only(Bottom + Horizontal))`, 5 botones.

Consecuencia medida: `innerHeight` pasó de `778` a `960` CSS px en un display de 1080×2400 @ 400 dpi (2.5× → 432×960 CSS px).

### 4.2 Auto-ocultado del chrome

`ObservableWebView.onScrollChanged` calcula el delta de scroll. Con un acumulador de 16 dp:

- Scroll hacia abajo → `chromeVisible = false` → las barras se animan fuera (`offset`).
- Scroll hacia arriba → `chromeVisible = true`.

Como el WebView **no cambia de tamaño**, mostrar/ocultar el chrome no provoca reflow ni saltos de scroll.

### 4.3 Configuración del WebView

| Ajuste | Valor | Motivo |
|---|---|---|
| `userAgentString` | Chrome móvil real | Evita layout de escritorio o de WebView en YouTube |
| `loadWithOverviewMode` | `true` | Ajuste inicial al ancho |
| `useWideViewPort` | `true` | Honra el `<meta viewport>` |
| `layoutAlgorithm` | `NORMAL` | Sin auto-escalado de texto según fabricante |
| `textZoom` | `100` | Idéntico en todos los equipos |
| `setSupportZoom` | `false` | El zoom por gestos rompe el layout responsive |
| `mediaPlaybackRequiresUserGesture` | `false` | Autoplay permitido |
| `setSupportMultipleWindows` | `true` | `target=_blank` (login de Google, YouTube) abre pestaña nueva |
| `javaScriptCanOpenWindowsAutomatically` | `true` | Popup con gesto del usuario |

### 4.4 Teclado

`AndroidManifest.xml`:

```xml
android:windowSoftInputMode="adjustNothing"
```

Con `adjustResize` la ventana se encogía al abrir el teclado, el área del WebView colapsaba y quedaba un borde negro tapando la pantalla. Con `adjustNothing` el teclado se superpone, como en un navegador real.

---

## 5. Reproducción multimedia

### 5.1 Flujo completo

```text
Página (video/audio)
   │ eventos 'playing' | 'pause' | 'ended' | 'emptied' | 'abort'
   ▼
window.BaphometMedia.setPlaying(true|false)
   │ @JavascriptInterface (hilo JS)
   ▼
MediaPlaybackController.onMediaStateChanged()
   ├─ true  → mediaActive = true  → MediaPlaybackService.start()
   └─ false → espera 2.5 s → mediaActive = false → MediaPlaybackService.stop()
   ▼
MediaPlaybackService (FGS mediaPlayback)
   └─ notificación IMPORTANCE_LOW, sin MediaStyle, sin MediaSession
```

El hook JS se inyecta en `onPageFinished` **y** en `doUpdateVisitedHistory` (YouTube navega como SPA y no recarga la página).

### 5.2 Botón "Detener"

La notificación ofrece **Detener**. El servicio invoca `MediaPlaybackController.pauseAll()`, que ejecuta en todos los WebViews:

```js
document.querySelectorAll('video,audio').forEach(v => { try { v.pause() } catch(e) {} })
```

Es importante pausar el contenido **real**: si solo se detuviera el servicio, la página volvería a reportar "reproduciendo" y el servicio se reiniciaría en bucle.

### 5.3 Restricciones del sistema

- `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` + `foregroundServiceType="mediaPlayback"`.
- Según la documentación de Android 14+, el tipo `mediaPlayback` **no tiene requisitos en runtime** (no exige MediaSession), pero sí el permiso y el tipo declarados.
- `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)` se invoca con el tipo explícito.
- El servicio devuelve `START_NOT_STICKY`: si el sistema lo mata, no se reinicia solo (evita bucles de notificación).

---

## 6. Persistencia

### 6.1 Modelo

`PreferencesRepository` usa DataStore Preferences con valores serializados en JSON:

| Categoría | Contenido | Clave |
|---|---|---|
| `QUICK_LINKS` | Accesos directos (título, URL) | `quick_links` |
| `HISTORY` | Historial de navegación | `history` |
| `FAVORITES` | Favoritos | `favorites` |
| `DOWNLOADS` | Descargas | `downloads` |
| `TABS` | Pestañas + sesión activa | `tabs` / `session` |
| `SETTINGS` | Tema, buscador, HTTPS-only, adblock, etc. | `settings` |

### 6.2 Mecanismo de carga por categoría

`BrowserState` marca cada categoría como "sucia" (`dirtyData`) o "guardada" (`StoredData`). Al arrancar, cada categoría se carga **solo si está sucia**, para que una interacción temprana del usuario no pise lo que se está restaurando.

### 6.3 Escrituras

- Todas las escrituras van en `Dispatchers.IO`.
- Se escriben snapshots inmutables: el estado no se muta mientras se serializa.
- `saveSession()` guarda las pestañas **de forma atómica** junto con la pestaña activa.
- `flushPersistence()` en `onStop` evita pérdida en cierre rápido.

---

## 7. Privacidad

### 7.1 Modo privado (fail-closed)

`BiometricGate`:

- Si el equipo no tiene biometría ni credencial configurada → `biometric_unavailable`, **no** se concede acceso.
- Al pasar a segundo plano (`onStop`) la pestaña privada se oculta y se elige una pestaña pública.
- Al cerrar la última pestaña privada: `WebStorage.deleteAllData()` + `removeAllCookies()` + `flush()`.
- Cookies de terceros deshabilitadas en las pestañas privadas (`setAcceptThirdPartyCookies(false)`).

### 7.2 Purga rápida

El botón "Purgar sesión" del Inicio:

1. `clearCache(true)` en todos los WebViews.
2. `WebStorage.getInstance().deleteAllData()`.
3. `CookieManager.removeAllCookies()` + `flush()`.
4. Solo se muestra el toast si la eliminación fue confirmada.

---

## 8. Bloqueo publicitario (Escudo Baphomet)

`AdBlockEngine` clasifica por **host** (con walk-up de etiquetas DNS, O(etiquetas) y no O(lista)):

- `adDomains`: ~170 dominios de redes publicitarias.
- `trackerDomains`: ~120 dominios de analítica, píxeles y fingerprinting.

En `shouldInterceptRequest`:

- Nunca se bloquea el frame principal.
- Se devuelve un `WebResourceResponse` vacío con el MIME correcto según la extensión (JS, CSS, imagen, fuente, medio, HTML).
- Las imágenes se sustituyen por un GIF transparente de 1×1.

`youtube.com`, `ytimg`, `googlevideo` y `gstatic` **no** están en las listas: no se rompe la reproducción.

El toggle del Escudo incrementa `adBlockVersion`; la página se recarga solo cuando cambia el valor, para que el efecto sea visible.

---

## 9. Descargas

- `setDownloadListener` construye una `DownloadManager.Request`.
- Se conservan el `User-Agent` y las cookies de la sesión.
- Se respeta `Content-Disposition` y se limpian caracteres inválidos del nombre.
- **Solo se registra en el historial si `DownloadManager.enqueue()` no lanzó excepción**: no hay descargas fantasma.
- Las descargas privadas nunca se persisten.

---

## 10. Accesos directos del Inicio

- `state.quickLinks` es la fuente de verdad; la UI es una proyección.
- `addQuickLink` / `updateQuickLink` / `removeQuickLink` marcan la categoría como sucia y persisten.
- Mantener presionado una bolita abre `EditQuickLinkDialog` con nombre y URL precargados, botones **Guardar** y **Eliminar**.
- Al editar, si la URL nueva ya existe en otra bolita, se elimina el duplicado y se conserva la entrada editada.

---

## 11. Decisiones y compromisos

| Decisión | Motivo | Riesgo aceptado |
|---|---|---|
| Edge-to-edge con chrome overlay | La página no debe perder alto; sin saltos al ocultar barras | El contenido queda parcialmente bajo el chrome (igual que en Chrome/Brave) |
| UA de Chrome móvil global | YouTube y similares necesitan comportarse como en un navegador real | Se pierde el token `wv` que algunos sitios usan para optimizaciones específicas de WebView |
| `adjustNothing` | El teclado no debe redimensionar el WebView | El campo del buscador queda siempre arriba, nunca tapado |
| Visibilidad forzada solo con multimedia activo | Evita consumo de CPU en segundo plano | El flag es global: si dos pestañas reportan a la vez, ambas se mantienen "visibles" |
| `START_NOT_STICKY` en el FGS | Evita bucles de reinicio del servicio | Si el sistema mata el proceso con contenido sonando, la reproducción se corta |
| LRU de 4 WebViews | Equilibrio entre continuidad y RAM en gama baja | La 5ª pestaña se recrea al volver (se pierde la posición de scroll) |
| `applicationIdSuffix = ".v2"` (debug) | Aislar del conflicto de instalación con el paquete anterior | **Debe quitarse antes de release** |
