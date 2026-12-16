# Informe técnico — Baphomet Navigatio

> Fecha: 14/12/2026  
> Estado: prototipo funcional verificado en dispositivo real, no productivo  
> Alcance: navegador Android con Compose, WebView, bloqueo publicitario, reproducción en segundo plano y persistencia local

### Documentos relacionados

| Documento | Contenido |
|---|---|
| [`README.md`](README.md) | Portada del proyecto: qué hace, cómo se instala, estado actual |
| [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md) | Arquitectura en detalle: WebView, layout, medios, persistencia, privacidad |
| [`docs/QA_Y_PRUEBAS.md`](docs/QA_Y_PRUEBAS.md) | Plan de QA, matriz de dispositivos, casos verificados y pendientes |
| [`docs/PROBLEMAS_Y_PROPUESTAS.md`](docs/PROBLEMAS_Y_PROPUESTAS.md) | Inventario de problemas abiertos, propuestas y roadmap |
| [`docs/BITACORA.md`](docs/BITACORA.md) | Bitácora cronológica: qué se hizo, por qué y qué quedó abierto |
| [`docs/ENTREGABLES.md`](docs/ENTREGABLES.md) | Generación de APK/ZIP, checksums y publicación de releases |

---

## 1. Resumen ejecutivo

Baphomet Navigatio es un navegador Android ligero, enfocado en privacidad.  
Actualmente es un **prototipo funcional**, con arquitectura simple de un módulo único (`:app`), UI en Compose y WebView nativo.

**Lo que ya funciona (verificado en un Moto G72 real, Android 13, 1080×2400):**
- Navegación por pestañas y multi-WebView (máximo 4 vivos, con LRU).
- **Página a pantalla completa**: la web ocupa el 100% del display; el chrome del navegador es una barra flotante compacta que se oculta al hacer scroll. Antes la página perdía 182 px de alto (778 de 960 px útiles).
- **User-Agent de Chrome móvil real**: YouTube y otros sitios entregan su versión móvil completa en lugar de una versión recortada o "estilo app".
- **Reproducción multimedia en segundo plano y con la pantalla apagada**, vía servicio en primer plano tipo `mediaPlayback` con notificación minimalista (sin `MediaSession` ni tarjeta multimedia).
- Persistencia de historial, favoritos, pestañas, descargas, ajustes y accesos directos.
- Bloqueo de publicidad por dominio (no toca dominios críticos de YouTube).
- Modo privado con biometría *fail-closed*.
- Lint sin errores y 19/19 tests unitarios en verde.

**Lo que todavía no está listo:**
- Distribución en producción (firma de release, quitar el sufijo `.v2`).
- Cobertura de UI tests.
- Modo privado todavía no aislado a nivel de cookies de primera parte.
- Adblock solo por dominios: no cubre reglas de URL ni listas EasyList.

---

## 2. Stack y decisiones técnicas

| Área | Decisión |
|---|---|
| Lenguaje | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Navegación | `currentScreen` con enum `AppScreen`, sin Navigation Compose |
| WebView | `WebView` nativo con `ObservableWebView` custom |
| User-Agent | Derivado del UA real del dispositivo, sin tokens de WebView (`core/net/MobileUserAgent.kt`) |
| Reproducción BG | `MediaPlaybackService` (FGS `mediaPlayback`) + `MediaPlaybackController` + puente JS `MediaBridge`; notificación `IMPORTANCE_LOW` sin `MediaSession` |
| Persistencia | DataStore Preferences + JSON |
| DI | Hilt |
| Motor de bloqueo | Lista embebida de dominios en `AdBlockEngine` |
| Biometría | `BiometricPrompt` con `BiometricGate` |
| Modo privado | CookieManager + limpieza de WebStorage |
| Build | Gradle Kotlin DSL, AGP moderno, minSdk 26, targetSdk 36 |

**Nota importante:** el `debug` build usa `applicationIdSuffix = ".v2"`, por lo que el paquete final es `com.estalingradocorp.baphomet.v2`. Esto se hizo para probar instalaciones sin conflicto con versiones anteriores. **No debe considerarse la versión definitiva.**

---

## 2.bis Funcionalidades implementadas (inventario)

Inventario de todo lo que la app puede hacer hoy, con el estado de verificación de cada punto.

### Navegación y pestañas

| Función | Implementación | Estado |
|---|---|---|
| Pestañas múltiples | `BrowserState.tabs`, un `WebView` por pestaña | ✅ |
| Límite de 4 WebViews vivos | Política LRU en `BrowserScreen` | ✅ |
| Recuperación ante OOM del renderer | `onRenderProcessGone` → incrementa `rendererVersion` | ✅ |
| Atrás del sistema | `MainActivity.onBackPressedDispatcher` → `webView.goBack()` / navegación interna | ✅ |
| Recargar | `webView.reload()` | ✅ |
| Adelante | `webView.goForward()` | ✅ |
| Ir al inicio | `state.goHome()`; la pestaña Home es un estado, no un WebView | ✅ |
| Selector de pestañas | `TabsSheet` con miniature, título, URL y cierre | ✅ |
| Cierre de pestaña | Destruye el WebView, persiste sesión, re-sincroniza medios | ✅ |
| Favoritos | Alta/baja desde la barra y pantalla de Favoritos | ✅ |
| Historial | Registro por navegación, pantalla de Historial | ✅ |
| Descargas | `DownloadManager` con cookies y UA de la sesión | ✅ |
| Búsqueda | La barra detecta URL vs. término y usa el buscador configurado | ✅ |
| Sugerencias | `AddressSuggestions` con selección funcional | ✅ |
| Esquemas externos (`mailto`, `tel`, `intent`, `youtube`) | `openExternalUrl()` → app externa | ✅ |
| `target=_blank` / popups | `setSupportMultipleWindows(true)` + bridge de popup → pestaña nueva | ✅ |
| HTTPS-only | Redirección de `http://` a `https://` | ✅ |
| Errores de carga | `ErrorState` con reintento | ✅ |
| Pantalla completa de video | `WebChromeClient.onShowCustomView` → `customView` a pantalla completa unificada | ✅ |

### Chrome (interfaz)

| Función | Implementación | Estado |
|---|---|---|
| Barra superior compacta (píldora 44 dp) | `AddressBar` + Escudo + menú, overlay translúcido | ✅ |
| Barra inferior en píldora | Home · Atrás · Adelante · Recargar · Pestañas | ✅ |
| Auto-ocultado al hacer scroll | `ObservableWebView.onScrollChanged` con umbral de 16 dp | ✅ |
| Iconos visibles | `contentColor` explícito en `Surface`/`AddressBar`/Inicio | ✅ |
| Menú de opciones | `BrowserMenu` | ✅ |
| Diálogo de edición de acceso directo | `EditQuickLinkDialog` (Guardar / Eliminar) | ✅ |
| Hojas de descargas, pestañas, menú | `DownloadsSheet`, `TabsSheet` | ✅ |
| Tema claro / oscuro | `themeMode` persistido, Material 3 | ✅ |

### Privacidad

| Función | Implementación | Estado |
|---|---|---|
| Modo privado con biometría | `BiometricGate` *fail-closed* | ✅ |
| Cookies de terceros desactivadas en privada | `setAcceptThirdPartyCookies(false)` | ✅ |
| Purga completa | Caché + DOM Storage + cookies + `flush()` | ✅ |
| Purga desde el Inicio | Botón "Purgar sesión" con confirmación | ✅ |
| Escudo Baphomet (adblock) | `AdBlockEngine` por dominio, toggle con recarga | 🟡 Solo dominios |
| HTTPS-only | Ajuste persistente | ✅ |
| Ocultar pestaña privada en segundo plano | `MainActivity.onStop()` | ✅ |
| Perfil privado aislado (cookies de 1ª parte) | — | ❌ No implementado |

### Medios

| Función | Implementación | Estado |
|---|---|---|
| Reproducción en segundo plano | FGS `mediaPlayback` + puente JS | ✅ Implementado |
| Reproducción con pantalla apagada | Visibilidad de ventana forzada a `VISIBLE` | 🔄 Sin validación final del usuario |
| Notificación minimalista (sin encender pantalla) | `IMPORTANCE_LOW`, sin `MediaSession`/`MediaStyle` | 🔄 Sin validación final del usuario |
| Botón "Detener" de la notificación | Pausa el contenido real en todas las pestañas | 🔄 Sin validación final del usuario |
| Detección de reproducción | Hook JS `playing/pause/ended/emptied/abort` → `MediaBridge` | ✅ |
| Antidebounce de 2,5 s | `MediaPlaybackController` | ✅ |

### Inicio, datos y ajustes

| Función | Implementación | Estado |
|---|---|---|
| Inicio con accesos directos | `HomeScreen` + `quickLinks` persistidos | ✅ |
| Editar / eliminar / agregar accesos | Diálogo de edición + alta desde el navegador | ✅ |
| Panel de privacidad del Inicio | Resumen del estado del Escudo y HTTPS-only | ✅ |
| Ajustes | Tema, buscador, HTTPS-only, Escudo, limpieza al salir | ✅ |
| Persistencia por categoría | `PreferencesRepository` + `dirtyData`/`StoredData` | ✅ |
| Sesión restaurada al reiniciar | `saveSession()` atómico | ✅ |
| Escrituras fuera del hilo principal | `Dispatchers.IO` | ✅ |

---

## 3. Arquitectura del proyecto

```text
Baphomet Navigatio/
├── app/
│   ├── src/main/
│   │   ├── java/com/estalingradocorp/baphomet/
│   │   │   ├── BaphometApp.kt
│   │   │   ├── MainActivity.kt
│   │   │   ├── MediaPlaybackService.kt
│   │   │   ├── core/
│   │   │   │   ├── data/
│   │   │   │   │   └── PreferencesRepository.kt
│   │   │   │   ├── net/
│   │   │   │   │   └── MobileUserAgent.kt
│   │   │   │   ├── privacy/
│   │   │   │   │   ├── AdBlockEngine.kt
│   │   │   │   │   └── BiometricGate.kt
│   │   │   │   └── theme/
│   │   │   └── ui/
│   │   │       ├── browser/
│   │   │       ├── home/
│   │   │       ├── history/
│   │   │       ├── favorites/
│   │   │       ├── settings/
│   │   │       └── components/
│   └── src/test/
│       └── java/com/estalingradocorp/baphomet/
│           ├── BrowserLogicTest.kt
│           └── MobileUserAgentTest.kt
└── app/src/androidTest/
```

### Módulos funcionales

1. **Núcleo de navegación**
   - `BrowserState` mantiene pestañas, historial, favoritos, descargas y ajustes.
   - Cada pestaña es un `BrowserTab` con estado Compose (URL, título, errores, favicon, estado de navegación).
   - `MainActivity` coordina la UI y el ciclo de vida global de los WebViews.

2. **Navegación web**
   - `BrowserScreen` monta un `WebView` por pestaña.
   - Los WebViews se guardan en un `MutableMap<String, ObservableWebView>` controlado por `tab.id`.
   - Se destruyen WebViews de pestañas cerradas.
   - Se destruye un máximo de 4 WebViews activos en memoria para limitar consumo.
   - El WebView ocupa **toda la pantalla** (edge-to-edge). Las barras del navegador son overlays flotantes: no redimensionan la página, por lo que no hay saltos ni "bordes negros".

3. **Identidad de navegador (`core/net/MobileUserAgent.kt`)**
   - Parte del `WebSettings.getDefaultUserAgent()` real del dispositivo.
   - Elimina el token `; wv` y `Version/4.0`, y normaliza la versión de Chrome a `X.0.0.0`.
   - Motivo: con el token `wv` YouTube detecta un WebView y sirve su layout "estilo app" (reproductor mini letterboxed con barras negras laterales) y puede bloquear la reproducción. Con el UA de Chrome móvil el sitio se comporta igual que en Brave/Chrome.
   - Cubierto por `MobileUserAgentTest` (5 tests).

4. **Reproducción en segundo plano (`MediaPlaybackService.kt`, `MediaPlaybackController.kt`, `MediaBridge.kt`)**
   - `ObservableWebView` fuerza visibilidad de ventana `VISIBLE` mientras hay reproducción: sin eso, Chromium marca la página como *hidden*, dispara la Page Visibility API y **el propio sitio (YouTube) pausa el video** al apagarse la pantalla.
   - `MediaBridge` (puente JS, único método `setPlaying(boolean)`) informa desde la página si hay video/audio sonando.
   - `MediaPlaybackController` mantiene el servicio **solo mientras hay reproducción real**: la notificación aparece cuando empieza el contenido y desaparece al pausar.
   - Notificación minimalista: `IMPORTANCE_LOW`, sin sonido, sin tarjeta multimedia ni `MediaSession` (antes generaba una tarjeta en el candado que encendía la pantalla a cada rato).
   - `MainActivity.onPause()` **no** pausa los WebViews: el audio/video sigue con la pantalla apagada.
   - Botón "Detener" de la notificación: pausa el contenido real de todas las pestañas y corta el servicio.

5. **Persistencia**
   - `PreferencesRepository` persiste con DataStore.
   - Guarda quick links, historial, favoritos, descargas, tema, HTTPS-only, pestañas y ajustes de limpieza al salir.
   - Escrituras fuera del hilo principal con snapshots inmutables.
   - Flush on `onStop` para evitar pérdida en cierre rápido.

6. **Bloqueo publicitario**
   - `AdBlockEngine.classify(url)` clasifica dominios de anuncios o trackers.
   - Se usa en `WebViewClient.shouldInterceptRequest` para bloquear subrecursos.
   - Se permite respuesta vacía con MIME correcto.
   - `youtube.com`, `ytimg`, `googlevideo` y `gstatic` **no** están en las listas: no rompen la reproducción.

7. **Modo privado y biometría**
   - `BiometricGate` controla el acceso.
   - Al abrir pestaña privada se exige autenticación.
   - Al cerrar la última pestaña privada se limpian cookies y WebStorage.
   - Al pasar a segundo plano, la pestaña privada se deja de mostrar.

---

## 4. Flujo de la aplicación

1. `MainActivity` crea `BrowserState` y el registro de WebViews.
2. `BrowserScreen` muestra la pestaña activa a pantalla completa.
3. La barra superior flotante permite navegar, buscar y abrir pestañas; se oculta al hacer scroll hacia abajo.
4. La barra inferior flotante (píldora) expone Home, Back, Forward, Refresh y contador de pestañas.
5. El WebView recibe eventos de scroll y muestra/oculta el chrome **sin cambiar el tamaño del viewport**.
6. El estado de la pestaña se sincroniza con el WebView real mediante `doUpdateVisitedHistory`.
7. Al cerrar una pestaña se destruye su WebView y se persiste la sesión.
8. Al abrir una pestaña web se levanta `MediaPlaybackService`; al volver al Inicio se detiene.
9. Al pasar a segundo plano NO se pausan los WebViews (para no cortar la reproducción).

---

## 5. Estado actual de la calidad

| Área | Estado |
|---|---|
| Build | Compila (BUILD SUCCESSFUL) |
| Lint | 0 errores (58 warnings + 1 informativo) |
| Tests unitarios | 19/19 |
| Tests instrumentados | Existen (2 tests en `ExampleInstrumentedTest`), compilan, pero no hay dispositivo conectado para ejecutarlos |
| Cobertura de tests | Baja, limitada a lógica pura + User-Agent |
| QA en dispositivo real | Hecho en Moto G72 (Android 13) vía ADB + DevTools remoto del WebView |
| Instalación | **Resuelta por ADB** (`Success`); el fallo anterior era del gestor de archivos / estado previo del paquete |
| Release | **No listo** |

### Herramientas de diagnóstico usadas en el dispositivo
- `adb shell dumpsys audio` → confirma que el audio del WebView sigue en `state:started`.
- `adb shell dumpsys activity services` → confirma el FGS en primer plano.
- DevTools remoto del WebView (`adb forward tcp:9222 localabstract:webview_devtools_remote_<pid>`) → permite leer `innerWidth/innerHeight`, `devicePixelRatio`, `navigator.userAgent`, el `meta viewport` y las medidas reales del reproductor. El debugging remoto se activa **solo en builds debug**.

---

## 6. Arquitectura de build actual

```kotlin
android {
    namespace = "com.estalingradocorp.baphomet"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.estalingradocorp.baphomet"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".v2"
            versionNameSuffix = "-v2"
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}
```

**Importante:** el sufijo `.v2` en debug fue introducido para resolver un conflicto de instalación.  
Debe removerse antes de cualquier release, junto con la definición de la firma de producción.

---

## 7. Fallos / problemas abiertos

### 7.1 Instalación en Android 13 — RESUELTO

**Estado actual:** resuelto. `adb install -r` devuelve `Success` en Moto G72 / Android 13.

**Conclusión:** el APK era válido (firma v1+v2+v3, minSdk 26, lint 0 errores, 14/14 tests). El problema estaba en el flujo de instalación por gestor de archivos (Google Files) y en el estado residual del paquete, no en el binario. Se resolvió usando un `applicationId` alternativo (`.v2`) e instalación directa por ADB.

**Lección:** si un APK falla por "No se pudo instalar", hay que capturar el error real con `adb install` antes de tocar el binario.

### 7.2 Reproducción en YouTube y en segundo plano — corregido (validación del usuario pendiente)

**Causas encontradas y corregidas:**
1. **User-Agent de WebView (`; wv`)**: YouTube identificaba la app como WebView y servía su layout "estilo app" con reproductor mini letterboxed. Corregido con UA de Chrome móvil real (`core/net/MobileUserAgent.kt`).
2. **Viewport recortado**: la página recibía 778 px de alto en vez de 960 px (182 px perdidos en barras). Corregido con layout edge-to-edge.
3. **Teclado redimensionando la ventana**: `adjustResize` colapsaba el área del WebView y generaba el "borde negro" al buscar. Corregido con `windowSoftInputMode="adjustNothing"` (el teclado se superpone, como en un navegador real).
4. **Pantalla apagada = página "hidden"**: Chromium mapea la visibilidad de la ventana a la Page Visibility API y YouTube pausa el video. Corregido forzando visibilidad `VISIBLE` en el WebView mientras hay reproducción.
5. **Notificación invasiva**: el diseño anterior (MediaSession + MediaStyle) mostraba una tarjeta multimedia permanente que actualizaba el candado. Rediseñada: notificación simple, solo mientras suena algo.

**Pendiente de validación:** confirmar en el equipo que el reproductor queda 16:9 a pantalla completa, que el audio sigue con la pantalla apagada y que la notificación no vuelve a encender la pantalla.

### 7.2.bis Reproductor de YouTube a 147 px: causa raíz encontrada y corregida

**Estado actual:** corregido en código; verificado en navegador con el CSS real de YouTube y pendiente de la medición final en el Moto G72 (el teléfono se desconectó de USB durante la tanda).

**Síntoma:** en el WebView del Moto G72, el reproductor de YouTube mide `432×147` px (relación ~2.94:1, es decir "aplastado"), mientras que el mismo video con el mismo UA en un navegador Chromium mide `432×243` px (16:9 correcto).

**Causa raíz (medida, no supuesta):** el reproductor no estaba "mal dimensionado" por el WebView, sino por una **regla CSS de YouTube para orientación horizontal que se activa también en vertical**.

YouTube sirve el sitio móvil (`mweb`) con la caja del reproductor así:

```css
/* mweb.css / CSS inline de m.youtube.com */
.player-container .player-size { position: relative; width: 100%; padding-bottom: 56.25%; overflow: hidden }
@media (max-width: 930px) and (orientation: landscape) {
  .player-container .player-size { padding-bottom: calc(56.25% - 96px) }   /* ← la que se activaba */
}
```

En vertical el alto correcto es `432 × 0,5625 = 243 px` (16:9). La regla de horizontal resta 96 px para que el vídeo entre en la altura de la pantalla, y da exactamente `243 − 96 = **147 px**` — el valor medido en el dispositivo, al píxel. El resto de las medidas encaja también: `top: 48 px` es el `top` de `.player-container` de `mweb` (la barra de YouTube), y el vídeo de `196×147` es un 4:3 natural (`320×240`) encajado por altura dentro de la caja de 147 px.

**Por qué se activaba la regla de horizontal estando en vertical:** la media query `orientation` la evalúa el motor contra el tamaño de pantalla que declara la página, y en el WebView ese valor no coincide con la orientación real del dispositivo (el `WebView` mantiene `screen`/orientación heredada de la creación de la vista y el `Activity` declara `configChanges` de orientación, así que la vista no se recrea al rotar). La página cree que está en horizontal; la app sabe que está en vertical.

**Corrección aplicada (`ui/browser/BrowserScreen.kt`):** se inyecta, solo en `youtube.com` / `youtube-nocookie.com`, un CSS que devuelve la caja del reproductor a 16:9 a partir de la **orientación real del dispositivo**:

- **Vertical:** `padding-bottom: 0; height: auto; aspect-ratio: 16/9` → `432×243` a todo el ancho.
- **Horizontal:** `aspect-ratio: 16/9` con `width: min(100%, calc((100vh - 48px) * 16 / 9))` → el vídeo entra en la altura de la pantalla sin salirse, centrado.

Detalles de implementación:
- La inyección es **idempotente** (una sola etiqueta `<style id="baphomet-yt-player-fix">`) y se reinyecta al terminar cada carga, en cada navegación interna de YouTube (SPA) y al rotar el dispositivo.
- No se toca el `<video>` ni el modo a pantalla completa: solo la caja que reserva el espacio del reproductor.
- El script es inocuo fuera de YouTube (sale por el `hostname`).

**Verificación realizada:**

```text
Con el CSS real de YouTube, viewport 432×960 (Chromium):
1) vertical, CSS original de YouTube            → #player 432×243  (16:9 correcto)
2) vertical, regla landscape de YouTube (el bug) → #player 432×147  (reproduce el fallo medido)
3) vertical, con el fix de la app                → #player 432×243  (16:9 restaurado)
```

**Pendiente:** medir en el dispositivo (`#player` = `432×243`) con la app instalada y adjuntar captura; comprobar también el giro a horizontal.

**Trabajo propuesto (restante):**
- Medición final en hardware y captura de pantalla.
- Vigilar que YouTube no cambie la estructura de `mweb` (`.player-size` / `.player-container`): el CSS está escrito con los nombres reales del sitio y es inocuo si desaparecen.
- Evaluar una corrección de fondo: recrear el `WebView` al rotar para que `screen`/orientación que ve el motor se actualicen (evita depender del parche CSS).

### 7.3 AdBlock basado solo en dominios

**Estado actual:** funciona parcialmente.

**Problema:**
- Solo filtra dominios completos o subdominios.
- No filtra URLs de ad networks dinámicas.
- No bloquea inline scripts ni DOM por CSS selectors.
- No tiene listas actualizadas.

**Impacto:**
- No elimina anuncios visibles de algunos sitios.
- No detecta ads served desde dominios de primer nivel.

**Pendiente:**
- Implementar reglas de URL.
- O integrar una librería tipo AdBlock con reglas EasyList/EasyPrivacy.

### 7.4 Persistencia todavía básica

**Estado actual:** funciona, pero no es robusta a escala.

**Problemas:**
- Uso de JSON manual sobre DataStore.
- No hay esquemas versionados.
- No hay migraciones.
- No hay deduplicación ni índices.
- El historial puede crecer sin límite práctico.

**Pendiente:**
- Migrar a Room o usar DataStore con esquemas versionados.
- Definir límites y compactación.
- Añadir indices y búsqueda acelerada.

### 7.5 Modo privado incompleto

**Estado actual:** mejorado, pero no es perfectamente aislado.

**Problemas:**
- Cookies de terceros se desactivan, pero cookies de primeras partes se comparten.
- No hay separación real de perfiles dentro del proceso.
- WebStorage se limpia globalmente, no por pestaña.
- No hay forma de restaurar pestañas privadas.

**Pendiente:**
- Aislar perfil privado.
- Evitar compartir cookies de primeras partes con tabs normales.
- Definir política de destrucción de datos al cerrar sesión privada.

### 7.6 WebView lifecycle

**Estado actual:** funcional, pero se puede mejorar.

**Problemas:**
- El ciclo de vida depende de Compose y del ciclo de vida de `MainActivity`.
- Los WebViews de fondo se destruyen en `onTrimMemory`, pero no hay control de prioridad por pestaña.
- No se maneja bien la restauración de WebViews tras kill del sistema.
- No se tiene histórico real por pestaña.

**Pendiente:**
- Migrar a un WebViewManager con servicio o view holder.
- Guardar y restaurar `WebView.saveState()` de forma robusta.
- Definir política clara de evicción de tabs.

### 7.7 Testing

**Estado actual:** solo pruebas unitarias de lógica pura.

**Problemas:**
- No hay tests UI.
- No hay tests de integración con WebView real.
- No hay tests de rendimiento en gama baja.
- No hay tests de regresión de navegación.

**Pendiente:**
- Tests de UI con Espresso o Robolectric.
- Tests de rendimiento en Android 8, 10, 13.
- Smoke tests en CI.

---

## 8. Deuda técnica y riesgos

| Área | Riesgo | Impacto |
|---|---|---|
| Arquitectura | Estado global en `BrowserState` | Escalabilidad limitada |
| UI | Sin Navigation Compose | Difícil mantener rutas y deep links |
| WebView | Sin manager formal | Fugas y código disperso |
| WebView | Detección de WebView por cabeceras del sistema (`X-Requested-With`) | Algunos sitios pueden servir una variante degradada |
| Bloqueo | Solo dominios | Cobertura limitada |
| Persistencia | JSON en DataStore | Difícil evolucionar |
| Seguridad | Modo privado no aislado | Riesgo de filtración de datos |
| Build | Sufijo `.v2` en debug | Confusión en producción |
| Release | Sin firma de producción | Bloquea distribución |
| Docs | Poca documentación funcional | Onboarding lento |

---

## 9. Comandos útiles

### Build debug

```bash
gradlew --no-daemon :app:assembleDebug
```

### Lint

```bash
gradlew --no-daemon :app:lintDebug
```

### Tests

```bash
gradlew --no-daemon :app:testDebugUnitTest
```

### APK debug

```text
app/build/outputs/apk/debug/app-debug.apk
Package: com.estalingradocorp.baphomet.v2
Version: 0.1.0-v2
```

### Instalar desde ADB

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Diagnóstico del WebView en el dispositivo (solo debug)

```bash
adb forward tcp:9222 localabstract:webview_devtools_remote_<pid>
# luego abrir http://127.0.0.1:9222/json/list
```

### Verificar audio en segundo plano

```bash
adb shell dumpsys audio | findstr "state:started"
adb shell dumpsys activity services com.estalingradocorp.baphomet.v2
```

---

## 10. Próximos pasos sugeridos

### Prioridad alta

1. **Validación del usuario final** de la tanda actual: reproductor 16:9 en YouTube, reproducción con pantalla apagada y búsqueda sin bordes negros.
2. **Medir en el dispositivo la corrección del reproductor** (sección 7.2.bis): confirmar `#player` = `432×243` con la app instalada, adjuntar captura y comprobar el giro a horizontal.
3. **Quitar el sufijo `.v2`** del `debug` build antes de cualquier release.
4. **Definir release signing** y firma de producción.
5. **Aislar el modo privado** de cookies y storage.
6. **Migrar la persistencia a Room** o versión formal de DataStore.

### Prioridad media

1. **Reescribir navegación con Navigation Compose.**
2. **Mejorar el adblock con reglas de URL y listas dinámicas.**
3. **Extraer WebViewManager.**
4. **Añadir tests UI y smoke tests.**
5. **Evaluar aislamiento del User-Agent por dominio** (hoy es global) para poder usar el UA real de WebView donde convenga.
6. **Documentar el flujo de persistencia.**

### Prioridad baja

1. **Añadir telemetría local sin envío.**
2. **Definir métricas de rendimiento.**
3. **Optimizar iconos y recursos.**
4. **Añadir soporte a tablets.**
5. **Añadir soporte de perfiles múltiples.**

---

## 11. Información de onboarding para el PM

- El proyecto es un navegador Android ligero, pero todavía no productivo.
- La UI está lista y es coherente, aunque hay deuda técnica en arquitectura.
- La carga visual del navegador ya no recorta la página: es edge-to-edge con chrome flotante.
- La reproducción multimedia en segundo plano ya está implementada y es verificable por ADB.
- El bloqueo publicitario funciona como PoC, no como motor definitivo.
- La persistencia funciona y evita pérdida de datos, pero necesita migración a Room.
- El modo privado ya es útil, pero todavía se puede aislar mejor.
- El APK instala correctamente por ADB; el fallo histórico venía del gestor de archivos.
- No debe releasearse con el sufijo `.v2`.
- Debe definirse quién es responsable del ciclo de vida de WebView y del motor de bloqueo antes de escalar.

---

## 12. Resumen final

| Área | Estado |
|---|---|
| MVP | Listo |
| Calidad | Aceptable |
| Estabilidad | Mejorable |
| Seguridad | Parcial |
| Performance | Aceptable |
| Render de páginas | Verificado en dispositivo real |
| Reproducción en segundo plano | Implementada, validación final del usuario pendiente |
| Reproductor de YouTube | Causa raíz encontrada y corregida (CSS de YouTube para "landscape" aplicado en vertical); falta la medición en hardware (sección 7.2.bis) |
| Instalación | Resuelta (ADB) |
| Documentación | Completa: README, informe técnico y 5 documentos en `docs/` |
| Release | No listo |
| Deuda técnica | Alta en arquitectura, persistencia y testing |

El proyecto es funcional y verificable en hardware real.  
El mayor bloqueo hoy es **la preparación de release** (firma y sufijo `.v2`).  
El segundo es **el alto del reproductor de YouTube en el WebView** (sección 7.2.bis).  
El tercer mayor bloqueo es **definir una arquitectura más mantenible para WebView, persistencia y bloqueo publicitario**.
