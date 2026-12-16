# Problemas, propuestas y roadmap

Inventario abierto: qué está roto, qué limita el producto y qué se propone para resolverlo.

---

## 1. Problemas abiertos

### P-01 · Reproducción con la pantalla apagada sin validación final
**Severidad:** 🔴 Crítica · **Área:** Medios · **Estado:** implementado, sin validar por el usuario

Con la pantalla apagada, Android oculta la ventana y Chromium marca la página como `hidden`; YouTube (y cualquier sitio con la Page Visibility API) **pausa el video por su cuenta**. La app fuerza `VISIBLE` mientras hay contenido sonando y mantiene un servicio en primer plano.

**Qué falta:** confirmación del usuario de que el audio sigue sonando y de que la notificación no enciende la pantalla.

**Riesgo residual:** fabricantes como Motorola pueden matar la app en segundo plano pese al servicio en primer plano; en ese caso hay que pedir al usuario que excluya la app de la optimización de batería.

---

### P-02 · Identidad de paquete provisional
**Severidad:** 🔴 Crítica · **Área:** Build

El build debug usa `applicationIdSuffix = ".v2"` y `versionNameSuffix = "-v2"`, introducidos para aislar un conflicto de instalación con el paquete anterior. **No puede llegar a producción.**

**Propuesta:** quitar ambos sufijos, definir `versionCode` incremental y un esquema de `versionName` (por ejemplo `0.1.0`, `0.2.0`, `1.0.0`), y decidir la identidad final del paquete con el cliente.

---

### P-03 · Sin firma de release
**Severidad:** 🔴 Crítica · **Área:** Build

El build release no tiene `signingConfig`. Hoy solo se puede generar un APK debug.

**Propuesta:** keystore propio del cliente (nunca versionado en el repo), configuración por `gradle.properties` local o variables de entorno, y un `keystore.properties.example` en el repo como guía.

---

### P-04 · Modo privado no aislado de verdad
**Severidad:** 🟠 Alta · **Área:** Privacidad

Hoy el modo privado desactiva cookies de terceros y purga al cerrar la última pestaña privada, pero **las cookies de primera parte se comparten** con las pestañas normales: un sitio que reconozca la sesión puede seguir reconocyendo al usuario.

**Propuesta:** evaluar `WebView.setDataDirectorySuffix()` con un proceso separado para las pestañas privadas (aisla cookies y WebStorage por perfil), o un `WebView` en un `android:process` dedicado.

---

### P-05 · Bloqueador de anuncios limitado a dominios
**Severidad:** 🟠 Alta · **Área:** Privacidad / Producto

`AdBlockEngine` solo filtra dominios completos o sus subdominios. No cubre:
- URLs dinámicas de ad networks (parámetros de tracking).
- Scripts inline.
- Elementos por selector CSS.
- Listas mantenidas (EasyList / EasyPrivacy).

**Propuesta:** sumar un evaluador de reglas por patrón de URL con listas embebidas versionadas y opción de descargarlas; mantener el matching de dominios como base rápida.

**Riesgo:** los falsos positivos pueden romper sitios. Mitigación: empezar con las listas de ads únicamente y medir.

---

### P-06 · Persistencia en JSON sobre DataStore
**Severidad:** 🟠 Alta · **Área:** Datos

El historial, favoritos, descargas y accesos se guardan como JSON serializado dentro de DataStore. No hay esquema versionado, ni migraciones, ni consultas, ni límites de tamaño.

**Propuesta:** migrar a Room con:
- Tablas `history`, `favorites`, `downloads`, `quick_links`.
- Índices por fecha y por URL.
- Migraciones versionadas desde el esquema JSON actual.
- Política de retención configurable (por ejemplo 90 días para el historial).

---

### P-07 · Sin `WebViewManager`
**Severidad:** 🟡 Media · **Área:** Arquitectura

El registro de WebViews vive en `MainActivity` (map mutable) y la política LRU está en `BrowserScreen`. La lógica está partida en dos lugares y no hay una abstracción clara.

**Propuesta:** `WebViewManager` con:
- Registro por `tabId`.
- Política LRU configurable.
- Recuperación ante `onRenderProcessGone`.
- Callbacks de estado (scroll, fullscreen, descarga).

---

### P-08 · Sin CI ni tests de UI
**Severidad:** 🟡 Media · **Área:** Calidad

Los 19 tests unitarios cubren lógica pura. No hay pipeline, ni tests instrumentados en ejecución, ni pruebas de regresión de navegación.

**Propuesta:** GitHub Actions con:
- `assembleDebug` + `lintDebug` + `testDebugUnitTest` en cada push.
- Tests de Compose UI para Inicio, Ajustes y modo privado.
- Smoke test de navegación (abrir URL → verificar título → ir atrás).

---

### P-09 · Detección de WebView por cabeceras del sistema
**Severidad:** 🟡 Media · **Área:** WebView

El UA ya es de Chrome móvil, pero toda petición del WebView incluye la cabecera `X-Requested-With: com.estalingradocorp.baphomet.v2`, que algunos sitios usan para servir una variante degradada. No es posible quitar esa cabecera desde `shouldInterceptRequest` sin reescribir las peticiones.

**Propuesta:** monitorear si algún sitio importante se comporta peor que en Brave; si aparece, evaluar unUA por dominio (hoy es global) o una capa de proxy propio.

---

### P-10 · Historial sin búsqueda ni agrupación
**Severidad:** 🟢 Baja · **Área:** Producto

El historial es una lista cronológica sin búsqueda, sin filtros y sin agrupación por día.

**Propuesta:** pantalla con búsqueda por título/URL, agrupación por fecha y acciones de borrar por entrada o por rango.

---

### P-11 · Descargas sin progreso visible
**Severidad:** 🟢 Baja · **Área:** Producto

`DownloadManager` notifica el progreso fuera de la app; dentro solo hay una hoja con el registro.

**Propuesta:** consultar `DownloadManager` periódicamente para mostrar tamaño, velocidad y estado, con acción de cancelar y reintentar.

---

### P-12 · Aviso de notificaciones solicitado sin contexto
**Severidad:** 🟢 Baja · **Área:** UX

`POST_NOTIFICATIONS` se pide al abrir la app, aunque el permiso solo importa para el aviso de reproducción en segundo plano.

**Propuesta:** pedirlo la primera vez que se detecte reproducción real, con un texto que explique para qué es.

---

### P-13 · Accesos directos sin reordenar ni ícono propio
**Severidad:** 🟢 Baja · **Área:** Producto

Hoy se puede editar título y URL, eliminar y agregar. No hay reordenamiento por arrastre ni ícono personalized (se usa el favicon del sitio o una inicial).

---

### P-14 · Sin soporte de tablets ni landscape
**Severidad:** 🟢 Baja · **Área:** Producto

La UI está pensada para teléfono en vertical. En landscape el chrome y las diálogos no se adaptan.

**Propuesta:** hoja de layouts con ancho de ventana, Barra de direcciones en formato extendido y hoja de pestañas a pantalla completa en landscape.

---

### P-15 · Reproductor de YouTube aplastado (147 px) en el WebView
**Severidad:** 🔴 Crítica · **Área:** WebView · **Estado:** corregido en código; pendiente la medición final en hardware

YouTube sirve el sitio móvil (`mweb`) con la caja del reproductor a `padding-bottom: 56.25%` (16:9) y, **dentro de `@media (max-width:930px) and (orientation:landscape)`**, con `padding-bottom: calc(56.25% - 96px)`. En el WebView esa media query se cumple también en vertical, así que el reproductor queda con `432 × 0,5625 − 96 = 147 px` de alto en vez de `243 px`: el vídeo se ve aplastado.

**Causa raíz:** el valor de `orientation` que ve la página no coincide con la orientación real del dispositivo (el `WebView` no se recrea al rotar porque el `Activity` declara `configChanges` de orientación).

**Solución aplicada:** se inyecta, solo en dominios de YouTube, un CSS que fija la caja del reproductor a `aspect-ratio: 16/9` tomando como referencia la orientación **real** del dispositivo (en vertical, 16:9 a todo el ancho; en horizontal, 16:9 ajustado a la altura de la pantalla). La inyección es idempotente y se reinyecta al cargar, al navegar dentro de YouTube y al rotar.

**Verificación:** reproducido el fallo exacto (`432×147`) y la corrección (`432×243`) con el CSS real de YouTube en Chromium. Falta la medición en el Moto G72.

**Riesgo residual:** si YouTube renombra sus clases (`player-size`, `player-container`), el CSS deja de aplicar y el reproductor vuelve a 147 px. Por eso conviene una verificación periódica y, a medio plazo, recrear el `WebView` al rotar para que la orientación que ve el motor sea siempre la real.

---

## 2. Propuestas de mejora

### PR-1 · Aislar el modo privado por perfil
**Esfuerzo:** medio · **Impacto:** alto · **Riesgo:** medio

Proceso Android dedicado (`android:process=":private"`) o `WebView.setDataDirectorySuffix()` con inicialización temprana en `Application`. Aísla cookies, caché y WebStorage de las pestañas privadas.

**Cómo probarlo:** iniciar sesión en un sitio con una pestaña normal y otra privada; comprobar que la sesión privada no la reconoce.

---

### PR-2 · Motor de bloqueo con reglas de URL
**Esfuerzo:** medio-alto · **Impacto:** alto · **Riesgo:** medio

Sumar al matching de dominios un evaluador de reglas tipo EasyList (patrones de URL, except rules, filtros de elementos). Descargar listas en background y cachearlas con fecha de vigencia.

**Cómo probarlo:** medir anuncios visibles antes/después en un set de 10 sitios y verificar que ninguno se rompe.

---

### PR-3 · Room para el historial
**Esfuerzo:** medio · **Impacto:** medio · **Riesgo:** bajo

Migración desde el JSON actual con una primera versión de esquema y lectura de ambas fuentes durante la transición.

**Cómo probarlo:** reiniciar la app tras la migración y comprobar que historial, favoritos, descargas y accesos siguen intactos.

---

### PR-4 · `WebViewManager`
**Esfuerzo:** medio · **Impacto:** medio · **Riesgo:** bajo

Extraer el registro de WebViews y la política LRU a una clase propia con estado observable, y dejar `MainActivity` y `BrowserScreen` solo con la UI.

**Cómo probarlo:** abrir 8 pestañas y recorrerlas: no debe haber recreation en las 4 más recientes ni fugas de memoria.

---

### PR-5 · Pipeline de CI
**Esfuerzo:** bajo · **Impacto:** medio · **Riesgo:** bajo

Workflow de GitHub Actions con build, lint y tests en cada push; artifacts con el APK de debug para descarga.

**Cómo probarlo:** un push con un test rojo debe bloquear el pipeline.

---

### PR-6 · Descarga de video y audio
**Esfuerzo:** medio · **Impacto:** medio-alto (diferencial comercial) · **Riesgo:** medio-alto

Hoy solo se soporta la descarga nativa de `DownloadManager` (archivos directos). Many sites (YouTube incluido) no exponen la URL del medio.

**Advertencia:** la descarga de contenido protegido puede violar los términos del servicio de la plataforma y las leyes de propiedad intelectual. **Debe revisarse con el cliente antes de implementarse** y limitarse a material con licencia abierta o contenido propio.

---

### PR-7 · Sincronización de marcadores
**Severidad:** baja · **Esfuerzo:** medio

Exportar/importar favoritos, historial y accesos en un archivo JSON cifrado para migrar entre equipos.

---

## 3. Roadmap sugerido

### Trimestre 1 — Blindaje (bloqueantes de release)
1. Validación del usuario de reproducción en segundo plano (P-01).
2. Quitar el sufijo `.v2` y definir versionado (P-02).
3. Firma de release y keystore del cliente (P-03).
4. Pipeline de CI (PR-5).

### Trimestre 2 — Privacidad y bloqueo
5. Aislamiento real del modo privado (PR-1).
6. Motor de bloqueo con reglas de URL y listas (PR-2).
7. Monitoreo de la detección de WebView por cabeceras (P-09).

### Trimestre 3 — Datos y arquitectura
8. Migración a Room (PR-3).
9. `WebViewManager` (PR-4).
10. Historial con búsqueda y agrupación (P-10).
11. Descargas con progreso (P-11).

### Backlog de producto
12. Descarga de video con revisión legal previa (PR-6).
13. Marcadores exportables (PR-7).
14. Accesos directos reordenables con ícono (P-13).
15. Soporte de tablets y landscape (P-14).

---

## 4. Deuda técnica

| Área | Deuda | Consecuencia |
|---|---|---|
| Estado | Todo el estado en `BrowserState` (clase grande, mutable) | Difícil testear y razonar; riesgo de condiciones de carrera |
| UI | Sin Navigation Compose | Rutas y deep links manuales |
| WebView | Registro partido entre `MainActivity` y `BrowserScreen` | Fugas difíciles de detectar |
| Persistencia | JSON manual | Sin migraciones ni consultas |
| Strings | Español e inglés sin herramienta de traducción | Divergencia silenciosa entre locales |
| Build | Sufijo `.v2` y sin firma de release | No publicable |
| Tests | Solo lógica pura | Regresiones de UI sin cobertura |
| Documentación | Este set de documentos es el primero sistemático | Antes solo había comentarios en el código |