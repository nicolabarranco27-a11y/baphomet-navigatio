# QA y pruebas

Plan de calidad, resultados obtenidos y casos pendientes.

---

## 1. Estrategia

| Nivel | Herramienta | Cobertura actual |
|---|---|---|
| Unitario | JUnit 4 (JVM) | 19 tests: lógica del navegador, motor de bloqueo, User-Agent |
| Lint | Android Lint | 0 errores / 58 warnings + 1 informativo |
| Instrumentado | AndroidX Test + Compose UI Test | 2 tests en `ExampleInstrumentedTest` (compilan, **sin ejecución en CI**) |
| Manual en dispositivo | ADB + DevTools remoto del WebView | Flujos críticos verificados en Moto G72 |
| Automatizado en CI | — | **No existe** (propuesta pendiente) |

---

## 2. Resultados de la última corrida

```text
> Task :app:assembleDebug          BUILD SUCCESSFUL
> Task :app:lintDebug              0 errores (58 warnings + 1 informativo)
> Task :app:testDebugUnitTest      19/19 tests, 0 failures, 0 errors
```

| Suite | Archivo | Tests | Fallos | Errores |
|---|---|---|---|---|
| `AdBlockEngineTest` | `BrowserLogicTest.kt` | 5 | 0 | 0 |
| `NormalizeUrlTest` | `BrowserLogicTest.kt` | 5 | 0 | 0 |
| `BrowserStateTest` | `BrowserLogicTest.kt` | 4 | 0 | 0 |
| `MobileUserAgentTest` | `MobileUserAgentTest.kt` | 5 | 0 | 0 |
| **Total** | | **19** | **0** | **0** |

> Nota: `BrowserLogicTest.kt` es el archivo que hospeda tres clases de test (`AdBlockEngineTest`, `NormalizeUrlTest`, `BrowserStateTest`); los reportes XML de Gradle se generan por clase, no por archivo.

---

## 3. Matriz de dispositivos

| Dispositivo | Android | Pantalla | Densidad | CSS px | Resultado |
|---|---|---|---|---|---|
| Motorola Moto G72 | 13 | 1080×2400 | 400 dpi (2.5×) | 432×960 | ✅ Verificado |
| Emulador API 34 | 14 | — | — | — | ⚠️ No disponible (sin hypervisor) |
| Equipo gama baja (2 GB, Android 8/10) | 8 / 10 | — | — | — | ❌ No probado |

> Limitación del entorno: la PC de desarrollo no tiene hypervisor ni system images, por lo que no hay emulador viable. La validación de gama baja queda pendiente de hardware real.

---

## 4. Casos verificados en dispositivo

### Navegación y render
| # | Caso | Resultado | Evidencia |
|---|---|---|---|
| N1 | Página a pantalla completa | ✅ | `innerHeight = 960` de 960 CSS px |
| N2 | Sin scroll horizontal | ✅ | `scrollWidth == innerWidth == 432` |
| N3 | YouTube móvil (no escritorio) | ✅ | `m.youtube.com`, layout `watch-scroll` |
| N4 | `meta viewport` respetado | ✅ | `width=device-width, initial-scale=1.0` |
| N5 | DPR correcto | ✅ | `devicePixelRatio = 2.5` |
| N6 | Sin salto al ocultar la barra | ✅ | El WebView no cambia de tamaño |
| N7 | Barra inferior visible | ✅ | Corregido `contentColor` |
| N8 | Ancho del reproductor de YouTube | ✅ | `432 px` (elemento de video a ancho completo) |

### Privacidad
| # | Caso | Resultado |
|---|---|---|
| P1 | Modo privado sin biometría configurada | ✅ fail-closed, muestra `biometric_unavailable` |
| P2 | Pestaña privada oculta al pasar a segundo plano | ✅ |
| P3 | Purga completa (caché + DOM Storage + cookies) | ✅ |
| P4 | Cookies de terceros desactivadas en privada | ✅ |
| P5 | Descargas privadas no se persisten | ✅ |

### Persistencia
| # | Caso | Resultado |
|---|---|---|
| S1 | Sesión y pestaña activa sobreviven al reinicio | ✅ (`saveSession` atómico) |
| S2 | Historial, favoritos, descargas y ajustes | ✅ |
| S3 | Accesos directos persisten | ✅ |
| S4 | Interacción temprana no pisa la restauración | ✅ (carga por categoría con `dirtyData`) |
| S5 | Escrituras fuera del hilo principal | ✅ (`Dispatchers.IO`) |

### Controles
| # | Caso | Resultado |
|---|---|---|
| C1 | Todos los botones tienen función | ✅ (revisados uno por uno) |
| C2 | Mantener presionado una bolita abre edición | ✅ |
| C3 | Editar/eliminar acceso directo | ✅ |
| C4 | `mailto`/`tel`/`intent`/`youtube` abren apps externas | ✅ |
| C5 | Descargas sin registros fantasma | ✅ |
| C6 | Menú de búsqueda se cierra al tocar fuera | ✅ |

### Instalación
| # | Caso | Resultado |
|---|---|---|
| I1 | `adb install -r` | ✅ `Success` |
| I2 | Firma v1+v2+v3, certificado válido | ✅ |
| I3 | Instalación por gestor de archivos | ⚠️ Intermitente en Android 13 (no es un problema del APK) |

---

## 5. Casos pendientes de validar

| # | Caso | Prioridad | Responsable |
|---|---|---|---|
| V1 | **Audio sigue sonando con la pantalla apagada** | 🔴 Crítica | Usuario |
| V2 | La notificación aparece solo mientras hay contenido y no enciende la pantalla | 🔴 Crítica | Usuario |
| V3 | El botón "Detener" de la notificación pausa el video | 🟠 Alta | Usuario |
| V4 | Reproductor de YouTube a 16:9 completo (432×243) con un video normal | 🟠 Alta | Usuario + ADB |
| V5 | Reproducción en pantalla apagada en **otra** página (no solo YouTube) | 🟡 Media | Usuario |
| V6 | Rotación de pantalla con video reproduciéndose | 🟡 Media | Pendiente |
| V7 | Comportamiento con la app forzada a segundo plano por el sistema | 🟡 Media | Pendiente |
| V8 | Android 14/15: arranque del FGS `mediaPlayback` | 🟡 Media | Pendiente (requiere equipo API 34+) |
| V9 | Exclusión de la optimización de batería en Motorola | 🟡 Media | Pendiente |
| V10 | Modo privado: la sesión no reaparece tras reiniciar | 🟢 Baja | Pendiente |

---

## 6. Cómo reproducir el diagnóstico en dispositivo

```bash
# 1. Dispositivo autorizado
adb devices -l

# 2. Instalar
adb install -r app/build/outputs/apk/debug/app-debug.apk

# 3. Abrir DevTools remoto del WebView (solo build debug)
adb forward tcp:9222 localabstract:webview_devtools_remote_$(adb shell pidof com.estalingradocorp.baphomet.v2)
# luego: http://127.0.0.1:9222/json/list

# 4. Verificar audio activo
adb shell dumpsys audio | findstr "state:started"

# 5. Verificar servicio en primer plano
adb shell dumpsys activity services com.estalingradocorp.baphomet.v2

# 6. Apagar la pantalla y esperar 15 s, volver a consultar el paso 4
adb shell input keyevent 26
```

---

## 7. Tests instrumentados

`app/src/androidTest/java/com/estalingradocorp/baphomet/ExampleInstrumentedTest.kt` contiene 2 tests:

| Test | Qué verifica |
|---|---|
| `useAppContext` | El `packageName` del contexto coincide con `BuildConfig.APPLICATION_ID` (robusto ante el `applicationIdSuffix` provisional `.v2`) |
| `appContextIsUsable` | El recurso `app_name` existe y se puede resolver |

Estado: **compilan** (`assembleDebugAndroidTest` → BUILD SUCCESSFUL) pero **no se ejecutaron** porque no hay dispositivo ni emulador disponible en el entorno. Queda como paso de QA manual en un equipo real.

---

## 8. Checklist de release

- [ ] `assembleRelease` firmado con keystore de producción
- [ ] `versionCode` incremental y `versionName` con esquema definido
- [ ] Sufijo `.v2` removido del build debug
- [ ] ProGuard activo sin crashes por reglas faltantes
- [ ] Upgrade sobre una versión anterior instalada
- [ ] Instalación limpia en un equipo sin apps de prueba
- [ ] V1–V5 de la sección 5 validados por el usuario
- [ ] Permisos revisados en la ficha de la tienda
- [ ] CHANGELOG actualizado en `docs/BITACORA.md`
