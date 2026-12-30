# FilmCraft para Android

[FilmCraft](https://github.com/storytold/filmcraft) como aplicación instalable: su versión web
(motor Rust compilado a WebAssembly e interfaz egui originales) dentro de un WebView.
La web va incluida en la APK.

Requiere Android 10 o posterior. Funciona en horizontal.

## Obtener la APK con GitHub (sin instalar nada)

1. Crea un repositorio vacío en GitHub.
2. Sube esta carpeta **completa**, incluida la carpeta oculta `.github`:

   ```sh
   git init -b main
   git add .
   git commit -m "FilmCraft para Android"
   git remote add origin https://github.com/TU_USUARIO/TU_REPO.git
   git push -u origin main
   ```

3. En la pestaña **Actions** se ejecuta el flujo «APK». Al terminar, descarga un artefacto
   (es un .zip que contiene la .apk):

   | Artefacto | Versión web que lleva | Exporta MP4 |
   |---|---|---|
   | `FilmCraft-mp4-apk` | compilada desde el código Rust, con el arreglo de `parches/` | debería (sin probar) |
   | `FilmCraft-apk` | la oficial 0.21.1 | **no** |

   Las dos se compilan por separado: si la primera falla, la segunda sigue disponible.
   La primera tarda bastante más.

4. Pasa la .apk al teléfono, ábrela y permite «instalar aplicaciones desconocidas».

## Compilar en tu computadora

Con Android Studio o con Gradle 8.14 y el SDK de Android 35, prepara primero la web con
**uno** de estos dos:

```sh
scripts/preparar-web.sh   # descarga la oficial (sin MP4) y comprueba su SHA-256
scripts/compilar-web.sh   # la compila desde Rust con el arreglo (requisitos al inicio del archivo)
```

Después: `gradle :app:assembleRelease`. La APK queda en `app/build/outputs/apk/release/`.

## Firma y actualizaciones

Sin clave propia, la APK se firma con una clave de depuración que cambia en cada compilación de
GitHub: Android no dejará instalar una sobre otra. Desinstalar **borra los proyectos guardados
dentro de la app**, así que antes usa *File ▸ Save As* (queda una copia en Descargas).

Para poder actualizar, crea una clave una sola vez y guárdala en un lugar seguro:

```sh
keytool -genkeypair -keystore firma.jks -alias filmcraft -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 firma.jks      # en macOS: base64 -i firma.jks
```

Añade en el repositorio (Settings ▸ Secrets and variables ▸ Actions) los secretos
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD` y `KEY_ALIAS` (`filmcraft`). No subas `firma.jks`.

## Uso

- **Importar:** pestaña *Import ▸ Browse files…* abre el selector de Android.
- **Guardar y exportar:** los archivos quedan en **Descargas/FilmCraft**.
- **Tamaño de la interfaz:** *Settings ▸ Appearance ▸ UI Scale*.

## El problema del MP4

En la web oficial 0.21.1, exportar H.264 falla con
`cannot build the 1-thread pool: operation not supported on this platform`: el codificador
intenta crear hilos, algo que WebAssembly en esta compilación no permite. El parche hace que
en el navegador codifique en el hilo actual. Los demás formatos probados (ProRes, DNxHR, APV,
MJPEG, GIF, PNG, WAV, AAC, MP3, FLAC, AIFF) exportan sin el parche.

## Qué está probado y qué no

Probado en Chromium de escritorio simulando la pantalla de un teléfono, con la web oficial y un
sustituto del puente Android: arranque, importar con el selector, guardar el proyecto, exportar
los formatos citados.

**Sin probar:** la compilación de la APK, cualquier teléfono o WebView real, el sonido, el
rendimiento y la compilación de la web con el parche.

Conviene esperar exportaciones lentas: el motor web trabaja en un solo hilo y sin codificador
por hardware.

## Estructura

| Ruta | Contenido |
|---|---|
| `app/src/main/java/` | la actividad, el servidor de archivos locales y el guardado en Descargas |
| `app/src/main/assets/puente.js` | adaptaciones que se inyectan sin modificar la web original |
| `parches/` | el arreglo del motor para exportar MP4 |
| `scripts/` | preparar o compilar la versión web |

FilmCraft es de sus autores, bajo licencia MIT o Apache-2.0; la web descargada incluye sus avisos.
