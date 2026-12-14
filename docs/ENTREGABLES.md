# Entregables y publicación

Cómo generar el APK, el ZIP, los checksums y la release de GitHub.

---

## 1. Artefactos

| Artefacto | Contenido | Ubicación |
|---|---|---|
| `BaphometNavigatio-debug.apk` | APK instalable (build debug) | Raíz del proyecto |
| `BaphometNavigatio-debug.zip` | APK + `LEEME.txt` con instrucciones de instalación | Raíz del proyecto |
| `LEEME.txt` | Instrucciones de instalación que se empaquetan en el ZIP | Raíz del proyecto (versionado) |
| Release de GitHub | Mismos archivos adjuntos, con checksums en la descripción | [`Releases`](../../releases) |

Los binarios **no** se versionan en git (ver `.gitignore`): se publican como assets de release para no inflar el historial.

### Release publicada

| Campo | Valor |
|---|---|
| Repositorio | [`nicolabarranco27-a11y/baphomet-navigatio`](https://github.com/nicolabarranco27-a11y/baphomet-navigatio) (público) |
| Tag | `v0.1.0-debug` |
| URL | https://github.com/nicolabarranco27-a11y/baphomet-navigatio/releases/tag/v0.1.0-debug |
| Assets | `BaphometNavigatio-debug.apk`, `BaphometNavigatio-debug.zip` |
| Verificación | El `digest` que reporta GitHub coincide con el SHA-256 calculado localmente |

---

## 2. Generar los entregables

```bash
# 1. Build
export JAVA_HOME="/ruta/a/jdk-21"
./gradlew --no-daemon :app:assembleDebug

# 2. Copiar el APK a la raíz y regenerar el ZIP con LEEME.txt
#    (script de empaquetado: ver historial de la bitácora)

# 3. Verificar
sha256sum BaphometNavigatio-debug.apk BaphometNavigatio-debug.zip
```

En Windows (PowerShell):

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.11"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat --no-daemon :app:assembleDebug
Get-FileHash .\BaphometNavigatio-debug.apk -Algorithm SHA256
```

---

## 3. Checksums de la versión actual

```text
BaphometNavigatio-debug.apk
  tamaño   : 19.005.640 bytes
  SHA-256  : 97D21A4494DF87B7C934D99A5FDF9AB344486E58B2D6C0F8434B46C08DB90700

BaphometNavigatio-debug.zip
  tamaño   : 17.829.210 bytes
  SHA-256  : D8D6FD0D24D8C2492CE04EBD672A382EFE5BBFF1A907699829682C764B85CEB9
```

> Se recalculan en cada publicación: el valor de arriba corresponde a la build con la reproducción en segundo plano rediseñada (puente JS + visibilidad forzada + notificación minimalista).

---

## 4. Publicar una release en GitHub

```bash
# Crear el tag y la release con los binarios adjuntos
gh release create v0.1.0-debug \
  BaphometNavigatio-debug.apk \
  BaphometNavigatio-debug.zip \
  --title "Baphomet Navigatio 0.1.0 (debug)" \
  --notes-file release-notes.md
```

El `release-notes.md` debe incluir:
- Qué cambió desde la versión anterior.
- **Los checksums SHA-256** de ambos archivos.
- Requisitos (Android 8.0+) y el paso de instalación por ADB.
- Si el paquete cambió (`com.estalingradocorp.baphomet.v2`), indicarlo explícitamente para evitar conflictos de instalación.

---

## 5. Versionado

| Concepto | Valor actual | Nota |
|---|---|---|
| `versionCode` | `1` | Incremental en cada publicación |
| `versionName` | `0.1.0` | Esquema semántico simple |
| `versionNameSuffix` (debug) | `-v2` | **Provisional**, quitar antes de release |
| `applicationId` | `com.estalingradocorp.baphomet` | Final esperado |
| `applicationId` efectivo (debug) | `com.estalingradocorp.baphomet.v2` | Aísla del paquete anterior |

---

## 6. Firma

| Build | Esquemas | Clave |
|---|---|---|
| debug | v1 + v2 + v3 | Keystore de debug del SDK (`~/.android/debug.keystore`) |
| release | **sin definir** | Keystore del cliente, por definir (P-03) |

El build debug activa los tres esquemas a propósito: algunos instaladores de Android 13 rechazan APKs firmados solo con v2/v3.

Nunca versionar el keystore: está en `.gitignore` (`*.keystore`, `*.jks`).

---

## 7. Checklist antes de publicar

- [ ] `assembleDebug` termina en `BUILD SUCCESSFUL`
- [ ] Lint sin errores y tests en verde
- [ ] APK instalado y arrancado en un dispositivo real
- [ ] Los casos críticos de `docs/QA_Y_PRUEBAS.md` validados
- [ ] `LEEME.txt` actualizado (paquete, versión, requisitos)
- [ ] SHA-256 calculados y pegados en las notas de la release
- [ ] `versionCode` incremented
- [ ] `docs/BITACORA.md` actualizado con los cambios de la versión
- [ ] Ningún secreto en el commit (`git diff --cached` y `git status`)
