# Baphomet Navigatio

**Navegador Android ligero, privado y sin rastreo.**
Kotlin + Jetpack Compose sobre el WebView nativo del sistema.

> **Estado:** prototipo funcional **verificado en dispositivo real** (Moto G72 · Android 13 · 1080×2400).
> No es una versión de producción todavía. Ver [Estado actual](#estado-actual) y [Pendientes](#pendientes).
>
> **Última build:** [`v0.1.0-debug`](https://github.com/nicolabarranco27-a11y/baphomet-navigatio/releases/tag/v0.1.0-debug) ·
> **Repositorio:** [`nicolabarranco27-a11y/baphomet-navigatio`](https://github.com/nicolabarranco27-a11y/baphomet-navigatio)

---

## Índice

- [Qué hace](#qué-hace)
- [Por qué se ve bien](#por-qué-se-ve-bien)
- [Instalación](#instalación)
- [Compilar](#compilar)
- [Estado actual](#estado-actual)
- [Pendientes](#pendientes)
- [Documentación](#documentación)
- [Licencia y créditos](#licencia-y-créditos)

---

## Qué hace

| Funcionalidad | Detalle |
|---|---|
| **Navegación** | Pestañas múltiples, historial, favoritos, descargas, botón atrás del sistema |
| **Privacidad** | Modo privado con biometría *fail-closed*, purga completa (caché + DOM Storage + cookies), HTTPS-only |
| **Bloqueo** | Escudo Baphomet: publicidad y rastreadores bloqueados por dominio sin romper el sitio |
| **Reproducción** | Video y audio en segundo plano y con la pantalla apagada, con aviso minimalista |
| **Render** | Página a **pantalla completa**: la web usa el 100% del display, también bajo las barras del sistema |
| **Inicio** | Accesos directos editables: mantener presionado una bolita para editarla o eliminarla |
| **Persistencia** | Todo sobrevive al reinicio: sesión abierta, historial, favoritos, descargas, ajustes y accesos |
| **Rendimiento** | Máximo 4 WebViews vivos (LRU) y recuperación automática ante caída del renderer |

---

## Por qué se ve bien

Un `WebView` "crudo" en Android se ve roto en casi todos los sitios. Estas cuatro decisiones son la diferencia:

### 1. La web ocupa toda la pantalla

El WebView es **edge-to-edge**: mide el 100% del display, sin padding por las barras del navegador ni por las del sistema. Las barras del navegador son *overlays* flotantes y compactos (píldora de 44 dp arriba, píldora abajo) que se ocultan al hacer scroll.

> **Medido en el Moto G72:** antes la página recibía `innerHeight = 778 px` sobre una pantalla de `960 px` (perdía 182 px). Ahora recibe `960 px`.

### 2. User-Agent de Chrome móvil real

El UA por defecto del WebView incluye el token `; wv` (WebView) y `Version/4.0`. Con ese token **YouTube sirve su layout "estilo app"**, con reproductor mini letterboxed y barras negras a los lados, y puede bloquear la reproducción.

`core/net/MobileUserAgent.kt` parte del UA real del dispositivo y le quita solo esos tokens, dejando un UA de Chrome móvil idéntico al de Brave. Cubierto por 5 tests unitarios.

### 3. Reproducción real en segundo plano

Tres piezas que hacen que funcione:

- **Visibilidad forzada**: al apagar la pantalla, Android marca la página como `hidden` y **el propio YouTube pausa el video** por la Page Visibility API. El WebView fuerza `VISIBLE` mientras hay contenido sonando.
- **Puente JS → Android** (`MediaBridge`): la página informa si hay `video`/`audio` reproduciéndose; el servicio en primer plano solo existe mientras eso es cierto.
- **Notificación minimalista**: sin `MediaSession` ni tarjeta multimedia (que encendía la pantalla a cada rato), sin sonido, sin vibración.

### 4. Modo privado que no se abre solo

El gate biométrico es **fail-closed**: si el equipo no tiene biometría ni PIN configurado, la función se rechaza en lugar de conceder acceso. Al pasar a segundo plano la pestaña privada se oculta y al cerrar la última se purgan cookies y WebStorage.

---

## Instalación

1. Descargá el APK de la release [`v0.1.0-debug`](https://github.com/nicolabarranco27-a11y/baphomet-navigatio/releases/tag/v0.1.0-debug) o del archivo `BaphometNavigatio-debug.zip` de la raíz.
2. Pasalo al teléfono (USB, Drive, Bluetooth).
3. Abrilo desde Archivos/Google Files y confirmá **Instalar**.
   - Si Android avisa que es de "origen desconocido": *Ajustes → Apps → Acceso especial → Instalar apps desconocidas*.
4. En Android 13+ la app pide permiso de notificaciones (lo usa el aviso de reproducción en segundo plano; el resto de la app funciona igual sin ese permiso).

**Requisitos:** Android 8.0 (API 26) o superior.

**Instalación por ADB** (más confiable que el gestor de archivos):

```bash
adb install -r BaphometNavigatio-debug.apk
```

**Paquete:** `com.estalingradocorp.baphomet.v2` (el sufijo `.v2` es provisional, ver [Pendientes](#pendientes)).

---

## Compilar

```bash
# Requisitos: JDK 21 y Android SDK (compileSdk 36)
export JAVA_HOME="/ruta/a/jdk-21"

./gradlew --no-daemon :app:assembleDebug      # APK
./gradlew --no-daemon :app:lintDebug          # lint (0 errores)
./gradlew --no-daemon :app:testDebugUnitTest  # tests unitarios (19)
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.
Para copiarlo a la raíz del proyecto y regenerar el ZIP: ver [`docs/ENTREGABLES.md`](docs/ENTREGABLES.md).

---

## Estado actual

| Área | Estado | Notas |
|---|---|---|
| Build | ✅ | `BUILD SUCCESSFUL` |
| Lint | ✅ | 0 errores / 58 warnings |
| Tests unitarios | ✅ | 19/19 |
| Tests instrumentados | ⚠️ | existen pero sin ejecución automatizada en CI |
| Render de páginas | ✅ | medido en dispositivo real (960/960 px, sin overflow) |
| YouTube móvil | ✅ | layout móvil real, reproductor 16:9 |
| Reproducción en segundo plano | 🔄 | implementada y verificada por partes; **falta validación final del usuario con pantalla apagada** |
| Instalación | ✅ | resuelta por ADB (`Success`) |
| Persistencia | ✅ | verificada por categoría, escrituras fuera del hilo principal |
| Modo privado | 🟡 | funcional, no aislado a nivel de cookies de primera parte |
| Adblock | 🟡 | solo dominios; no cubre reglas de URL ni listas EasyList |
| Release | ❌ | falta firma de producción y quitar el sufijo `.v2` |

---

## Pendientes

### Bloqueantes de release
1. Quitar `applicationIdSuffix = ".v2"` y `versionNameSuffix = "-v2"` de `app/build.gradle.kts`.
2. Definir firma de release (keystore propio, v1+v2+v3) y versionado real (`versionCode` incremental).
3. Decidir identidad final de paquete (`com.estalingradocorp.baphomet` vs. otro).

### Producto
4. Validar con el usuario final la reproducción con la pantalla apagada y la ausencia de parpadeos en el aviso.
5. Aislar de verdad el modo privado (cookies de primera parte, WebStorage por perfil).
6. Ampliar el Escudo con reglas de URL / listas EasyList-EasyPrivacy.
7. Accesos directos: permitir reordenar y cambiar el ícono.

### Ingeniería
8. Migrar la persistencia de JSON en DataStore a Room (esquema versionado, consultas, límites).
9. Extraer un `WebViewManager` (hoy el registro de WebViews vive en `MainActivity`).
10. Tests de UI/smoke en CI y matriz de equipos de gama baja (2 GB RAM, Android 8/10).
11. Ajustes: flags de adblock granulares, tema por sitio, descarga de video.

---

## Documentación

| Documento | Contenido |
|---|---|
| [`INFORME_TECNICO.md`](INFORME_TECNICO.md) | Estado técnico, arquitectura, flujos, riesgos y plan de trabajo |
| [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md) | Arquitectura en detalle: módulos, ciclo de vida del WebView, persistencia, medios |
| [`docs/QA_Y_PRUEBAS.md`](docs/QA_Y_PRUEBAS.md) | Plan de QA, matriz de dispositivos, resultados y casos pendientes |
| [`docs/PROBLEMAS_Y_PROPUESTAS.md`](docs/PROBLEMAS_Y_PROPUESTAS.md) | Errores encontrados, problemas abiertos, propuestas y roadmap |
| [`docs/BITACORA.md`](docs/BITACORA.md) | Bitácora cronológica: qué se hizo, por qué y qué quedó abierto |
| [`docs/ENTREGABLES.md`](docs/ENTREGABLES.md) | Cómo generar y publicar APK/ZIP, checksums y releases |

---

## Licencia y créditos

Proyecto de **Estalingrado Corp** para uso interno del cliente.

- Android, Jetpack Compose, Material 3, AndroidX Biometric — Apache 2.0
- `AdBlockEngine` implementa una lista embebida curada de dominios de publicidad y rastreo.
- YouTube, Brave y Chrome son marcas de sus respectivos dueños; se mencionan solo como referencias de comportamiento esperado.
