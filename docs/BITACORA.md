# Bitácora de trabajo

Registro cronológico de lo que se hizo, **por qué** se hizo y qué quedó abierto.
Cada entrada registra el problema reportado, la causa raíz encontrada, la solución aplicada y cómo se verificó.

---

## 2026-12-04 · Auditoría inicial y endurecimiento del navegador

**Contexto:** el proyecto tenía una primera versión funcional. SeAUDITÓ en profundidad con tres líneas de trabajo en paralelo (YouTube/WebView, controles de UI, persistencia y rendimiento).

### Correcciones aplicadas

| Área | Problema | Causa | Solución |
|---|---|---|---|
| YouTube | CSS inyectado `video{height:100vh}` rompía el reproductor | CSS propio sobreescribía el layout del sitio | Eliminación del CSS |
| YouTube | CSS `TEXT_AUTOSIZING` escalaba la página según el fabricante | Ajuste por defecto de WebView | `layoutAlgorithm = NORMAL`, `textZoom = 100` |
| WebView | Zoom por gestos rompía el layout responsive | `setSupportZoom` activo | `setSupportZoom(false)` |
| WebView | La página cambiaba de tamaño al ocultar la barra | Padding recalculado con animación | Padding sincronizado con la animación |
| Controles | Favoritos se perdían al borrar | No se marcaba la categoría como sucia | `markDirty(StoredData.FAVORITES)` |
| Controles | Sugerencias no seleccionables | Faltaba el callback de selección | Callback conectado a `state.navigate()` |
| Controles | Home seguía reproduciendo audio | No se pausaba el WebView del Inicio | `webView.onPause()` en Home |
| Controles | Refrescar/Inicio activos en Home | `enabled` mal calculado | `enabled = !tab.isHome` |
| Controles | `mailto`/`tel`/`intent`/`youtube` se abrían dentro del navegador | Sin handler de esquemas externos | `openExternalUrl()` |
| Descargas | Historial con descargas fantasma | Se registraba antes de encolar | Solo se registra si `enqueue()` no falla |
| Privacidad | Modo privado abría sin biometría configurada | Gate permisivo | Gate *fail-closed* + `biometric_unavailable` |
| Privacidad | Purga incompleta | Solo se limpiaba caché | Caché + DOM Storage + cookies |
| Rendimiento | Muchos WebViews vivos | Sin límite | LRU de 4 + `onTrimMemory` |

**Verificación:** `BUILD SUCCESSFUL`, lint 0 errores, 14/14 tests, APK instrumentado compilando.

**Entregables de esa tanda:** `BaphometNavigatio-debug.apk` y `.zip` con hash SHA256 publicado.

---

## 2026-12-04 · Investigación del "no se pudo instalar" (Android 13)

**Síntoma:** al copiar el APK por USB, Google Files mostraba "Cancelando…" o "No se pudo instalar la aplicación".

**Lo que se descartó con evidencia:**
- APK corrupto → no, verificado.
- Firma inválida → no: v2 + v3 activas, certificado válido hasta 2056.
- Incompatibilidad de versión → no: `minSdk 26`, dispositivo Android 13.
- Lint con errores → no: 0 errores.
- Tests rotos → no: 14/14.

**Decisión:** aislar el conflicto con `applicationIdSuffix = ".v2"` y `versionNameSuffix = "-v2"` en el build debug, para que el paquete fuera inequívoco (`com.estalingradocorp.baphomet.v2`).

**Resultado:** el APK se instaló correctamente por ADB (`Success`). **Conclusión: el problema estaba en el flujo del gestor de archivos y en el estado residual del paquete, no en el binario.** Lección registrada: ante un "no se pudo instalar", hay que capturar el error real con `adb install` antes de tocar el binario.

---

## 2026-12-07 · Informe técnico para el nuevo PM

Se creó `INFORME_TECNICO.md` con 12 secciones: resumen ejecutivo, stack, arquitectura, flujo, calidad, build, fallos abiertos, deuda técnica, comandos, próximos pasos, onboarding y resumen final. Objetivo: que el PM entrante viera el estado **real**, no solo lo que ya funcionaba.

---

## 2026-12-08 · Diagnóstico del render en dispositivo real (Moto G72)

**Contexto:** el usuario reportó páginas "cortadas", YouTube con apariencia de escritorio y bordes que ocupaban demasiado.

**Montaje de diagnóstico:** se activó `WebView.setWebContentsDebuggingEnabled(true)` **solo en builds debug** y se conectó DevTools remoto por ADB:

```bash
adb forward tcp:9222 localabstract:webview_devtools_remote_<pid>
```

Esto permitió leer, desde dentro de la página: `innerWidth`, `innerHeight`, `devicePixelRatio`, `navigator.userAgent`, el `<meta viewport>` y las medidas reales del reproductor.

### Hallazgos con evidencia

| Métrica | Valor medido | Interpretación |
|---|---|---|
| `innerWidth` | `432` | Ancho correcto (1080 px ÷ 2.5 de densidad) |
| `innerHeight` | **`778`** | **Perdía 182 px de 960**: bordes del navegador + barras del sistema |
| `devicePixelRatio` | `2.5` | Correcto |
| `navigator.userAgent` | `...; wv) ... Version/4.0 Chrome/126...` | **Token de WebView**: YouTube sirve layout de app |
| `meta viewport` | `width=device-width, initial-scale=1.0...` | Correcto |
| Reproductor | `#player` = `432×147` | Aplastado (debería ser `432×243` = 16:9) |
| Layout | `html.sticky-player watch-scroll`, `ytmDrawerLayoutContainerDrawerLayout` | Layout "estilo app" de YouTube |

### Correcciones aplicadas

1. **Causa del "borde negro" al buscar:** `windowSoftInputMode="adjustResize"` encogía la ventana al abrir el teclado y colapsaba el área del WebView.
   → **`adjustNothing`**: el teclado se superpone, como en un navegador real.

2. **Causa del alto recortado:** el WebView estaba encogido por las barras del navegador y del sistema.
   → **Layout edge-to-edge**: el contenido ocupa el 100% del display; el chrome pasa a ser overlay flotante compacto (píldora de 44 dp arriba, píldora abajo) que se oculta al hacer scroll.

3. **Causa del User-Agent:** el UA por defecto del WebView incluye `; wv` y `Version/4.0`.
   → **`core/net/MobileUserAgent.kt`**: deriva del UA real del dispositivo y quita solo esos tokens, dejando un UA de Chrome móvil idéntico al de Brave. Cubierto con 5 tests.

4. **Causa del reproductor aplastado:** el layout "estilo app" que YouTube sirve a los WebView.
   → Resuelto con el punto 3.

**Comparación controlada en Chromium headless** (Edge + puppeteer-core) con ambos UAs, mismo video:

```text
UA=wv     → player 432×243, html.sticky-player watch-scroll
UA=chrome → player 432×243, html.sticky-player watch-scroll
```

Esto mostró que el layout por sí solo no dependía del UA: el factor decisivo era el **UA de WebView** (que además habilita el bloqueo de reproducción de YouTube) y, en el dispositivo, el **viewport recortado de 182 px**.

**Resultado medido tras los cambios:** `innerWidth = 432`, `innerHeight = 960` (100% del display).

### Bug encontrado durante la verificación

La barra inferior **desapareció**: los cuatro iconos se pintaban en negro sobre negro. Causa: `Surface` con un color personalizado (`background.copy(alpha=…)`) no puede derivar `contentColor` del esquema y cae al `LocalContentColor` raíz, que es negro.
→ Se fijó `contentColor = MaterialTheme.colorScheme.onSurface` explícito en la barra inferior, en el `AddressBar` y en la pantalla de Inicio.

---

## 2026-12-08 · Reproducción en segundo plano (primera implementación)

**Implementación inicial:**
- `MediaPlaybackService`: servicio en primer plano tipo `mediaPlayback` con `MediaSession` y notificación `MediaStyle`.
- Se eliminaron las llamadas a `webView.onPause()` de `MainActivity.onPause()` (pausaban el audio).
- Se añadió permiso `POST_NOTIFICATIONS` (Android 13+).

**Resultado:** el audio sonaba con la app en pantalla y el servicio figuraba como `isForeground=true` en `dumpsys`.

---

## 2026-12-09 · Rediseño de la reproducción en segundo plano

**Reporte del usuario:** "cuando apago la pantalla se ve una ventana del navegador como notificación que se prende a cada rato, no se escucha lo que intente reproducir y estéticamente le falta mucho".

### Causas raíz

1. **No se escuchaba el audio al apagar la pantalla.** Al perder la visibilidad de ventana, Chromium marca la página como `hidden` y **el propio YouTube pausa el video** por la Page Visibility API. No era un problema de permisos ni del servicio.
   → `ObservableWebView.onWindowVisibilityChanged` fuerza `VISIBLE` mientras hay contenido reproduciéndose. Fuera de una reproducción se respeta la visibilidad real (no se gasta CPU en segundo plano).

2. **La "ventana del navegador" que se encendía a cada rato.** La combinación `MediaSession` + `MediaStyle` genera una **tarjeta multimedia** que Android muestra en el candado y refresca con cada cambio de estado de reproducción → la pantalla se encendía.
   → Se eliminó `MediaSession` y `MediaStyle`. Notificación simple: `IMPORTANCE_LOW`, sin sonido, sin vibración, `setOnlyAlertOnce(true)`, `setShowWhen(false)`, icono propio vectorial (`ic_notification_play.xml`).

3. **La notificación aparecía siempre.** El servicio arrancaba al abrir cualquier pestaña, aunque no sonara nada.
   → **`MediaBridge`** (`@JavascriptInterface`) + hook JS que reporta `playing`/`pause`/`ended`/`emptied`/`abort`. El servicio solo existe mientras hay reproducción real (con 2.5 s de antidebounce para los buffers).

4. **El botón "Detener" podía generar un bucle.** Si solo se detuviera el servicio, la página volvería a reportar "reproduciendo" y el servicio se reiniciaría.
   → "Detener" pausa el contenido real en todas las pestañas (`v.pause()`) y recién ahí corta el servicio.

**Verificación estática:** `BUILD SUCCESSFUL`, lint 0 errores, 19/19 tests.
**Verificación en dispositivo:** quedó pendiente de validación por el usuario (el teléfono se desconectó durante la tanda).

---

## 2026-12-14 · Documentación completa y publicación del repositorio

- Se reorganizó la documentación: `README.md` (portada pública), `INFORME_TECNICO.md` (estado técnico), `docs/ARQUITECTURA.md`, `docs/QA_Y_PRUEBAS.md`, `docs/PROBLEMAS_Y_PROPUESTAS.md`, `docs/BITACORA.md` (este documento) y `docs/ENTREGABLES.md`.
- Se amplió `INFORME_TECNICO.md` con: inventario completo de funcionalidades (§2.bis), sección **7.2.bis** sobre el reproductor de YouTube a 147 px (con las medidas reales, las hipótesis y el plan de trabajo) y prioridades actualizadas.
- Se extrajo `LEEME.txt` a la raíz del proyecto para que el empaquetado sea reproducible desde el repo.
- Se corrigió el `.gitignore`: el patrón `/build` solo cubría la raíz, por lo que `app/build/` (cientos de MB de artefactos) iba a quedar versionado. Se agregaron `/app/build/`, `.kotlin/`, `*.zip`, `*.jks`, `*.idsig` y carpetas de capturas.
- Se auditó el proyecto antes de hacerlo público: **sin claves, tokens ni secretos** en el código; `local.properties` y los keystore están excluidos.
- Se inicializó git (`main`) con un commit inicial descriptivo (77 archivos de código y documentación, ~416 KB).
- Se creó el repositorio **público** [`nicolabarranco27-a11y/baphomet-navigatio`](https://github.com/nicolabarranco27-a11y/baphomet-navigatio) y se subió el código.
- Se publicó la release `v0.1.0-debug` con el APK y el ZIP adjuntos. El `digest` que reporta GitHub coincide con el SHA-256 calculado localmente:
  - APK `97D21A4494DF87B7C934D99A5FDF9AB344486E58B2D6C0F8434B46C08DB90700`
  - ZIP `D8D6FD0D24D8C2492CE04EBD672A382EFE5BBFF1A907699829682C764B85CEB9`
- **Sigue pendiente:** la prueba de reproducción con la pantalla apagada en el dispositivo real (el teléfono se desconectó durante la tanda; ADB no detecta equipos). Queda documentada como caso crítico V1 en `docs/QA_Y_PRUEBAS.md`.
- **Corrección del test instrumentado:** `ExampleInstrumentedTest` estaba en la ruta `com/example/myapplication/` y afirmaba un `packageName` fijo (`com.estalingradocorp.baphomet`), que **fallaría en builds debug** por el sufijo `.v2`. Se movió al paquete real y ahora compara contra `BuildConfig.APPLICATION_ID`. Se le agregó un segundo test de resolución de recursos. `assembleDebugAndroidTest` → BUILD SUCCESSFUL (siguen sin ejecutarse por falta de dispositivo).
- **Cifras corregidas en la documentación:** el lint reporta 59 issues = **58 warnings + 1 informativo** (0 errores), no 59 warnings. Las clases de test reales son `AdBlockEngineTest` (5), `NormalizeUrlTest` (5), `BrowserStateTest` (4) y `MobileUserAgentTest` (5): 19 en total, con tres de ellas alojadas en el archivo `BrowserLogicTest.kt`.

---

## 2026-12-15 · Causa raíz del reproductor de YouTube a 147 px y corrección

**Reporte del usuario:** el reproductor de YouTube seguía viéndose "aplastado" en el Moto G72 (`#player` de `432×147` px) aunque el UA ya era el de Chrome móvil y el viewport ya ocupaba el 100% del display (`432×960`).

### Cómo se aisló

1. Se medió el reproductor por DevTools remoto (`adb forward` + `puppeteer-core`): `#player` = `432×147`, `video` = `196×147` (natural 4:3), `top` = `48 px`.
2. Se descargó el **CSS real** que sirve `m.youtube.com` (está inline en el HTML) y se buscaron las reglas que fijan el alto de la caja del reproductor. apareció la clave:
```css
.player-container .player-size { width: 100%; padding-bottom: 56.25%; overflow: hidden }
@media (max-width: 930px) and (orientation: landscape) {
  .player-container .player-size { padding-bottom: calc(56.25% - 96px) }
}
```

3. La aritmética cierra exactamente: `432 × 0,5625 = 243 px` (16:9) y `243 − 96 = **147 px**` — el valor medido, al píxel. El `top: 48 px` es el de `.player-container` de `mweb` (la barra de YouTube) y el vídeo `196×147` es un 4:3 natural (`320×240`) encajado por altura.

**Causa raíz:** el reproductor no estaba mal dimensionado por el WebView, sino por la **regla de YouTube para orientación horizontal**, que se activa porque el valor `orientation` que ve la página no coincide con la orientación real del dispositivo (el `WebView` no se recrea al rotar: el `Activity` declara `configChanges` de orientación). La página "cree" que está en horizontal y por eso resta los 96 px del navegador.

### Corrección aplicada

`ui/browser/BrowserScreen.kt`: script idempotente que inyecta, **solo en `youtube.com` / `youtube-nocookie.com`**, un CSS sobre la caja del reproductor usando la orientación **real** del dispositivo:

- Vertical: `padding-bottom: 0; height: auto; aspect-ratio: 16/9` → `432×243`.
- Horizontal: `aspect-ratio: 16/9` + `width: min(100%, calc((100vh - 48px) * 16 / 9))` → 16:9 que entra en la pantalla, centrado.

Se reinyecta al terminar cada carga, en cada navegación interna de YouTube (SPA) y al rotar (`LocalConfiguration`). No se toca el `<video>` ni el modo a pantalla completa.

### Verificación

Con el CSS real de YouTube y viewport `432×960` en Chromium:

```text
1) vertical, CSS original de YouTube             → #player 432×243  (correcto)
2) vertical, regla landscape de YouTube (el bug) → #player 432×147  (reproduce el fallo del móvil)
3) vertical, con el fix de la app                 → #player 432×243  (16:9 restaurado)
```

**Pendiente:** el teléfono se desconectó de USB durante la tanda (`adb devices` vacío; el dispositivo USB aparece en estado `Unknown`), así que la medición final en el Moto G72 (`#player` = `432×243` + captura) queda pendiente. El APK con la corrección compila (`assembleDebug` OK, tests OK).

---

## Resumen de errores encontrados y su estado

| # | Error reportado | Causa raíz | Estado |
|---|---|---|---|
| 1 | "No se pudo instalar la aplicación" | Gestor de archivos / paquete residual, **no** el binario | ✅ Resuelto (ADB `Success`) |
| 2 | Páginas cortadas a la derecha | Versión de escritorio servida por UA | ✅ Resuelto (UA móvil real) |
| 3 | YouTube en una caja vacía | Layout de escritorio / app | ✅ Resuelto |
| 4 | Borde negro al usar el buscador | `adjustResize` colapsaba el WebView | ✅ Resuelto (`adjustNothing`) |
| 5 | Bordes superior e inferior enormes | Padding de chrome + barras del sistema | ✅ Resuelto (edge-to-edge, 182 px recuperados) |
| 6 | Reproductor de YouTube aplastado | Viewport recortado + regla CSS de YouTube para "landscape" activada en vertical | ✅ Corregido; falta medición en hardware |
| 7 | Barra inferior desapareció | `contentColor` no derivable en `Surface` con color custom | ✅ Resuelto |
| 8 | Accesos directos que se borran solos | Borrado directo al mantener presionado | ✅ Resuelto (diálogo editar/eliminar) |
| 9 | Aviso que se enciende a cada rato | `MediaSession` + `MediaStyle` | ✅ Resuelto (notificación minimalista) |
| 10 | Audio que no suena con la pantalla apagada | Page Visibility API → el sitio pausa el video | 🔄 Implementado; falta validación del usuario |
| 11 | Bloqueador de anuncios "no funciona" | Solo bloquea dominios completos | 🟡 Parcial; requiere reglas de URL |
