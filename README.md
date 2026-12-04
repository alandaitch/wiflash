# Wiflash

**Conectate al Wi‑Fi con una foto.** Apuntá la cámara al papel con la contraseña. Wiflash lee el nombre de la red y la clave. Podés corregirlos antes de conectarte.

## Descargá la app

| Plataforma | Descarga | Requisitos |
| --- | --- | --- |
| iPhone | [Abrir en App Store](https://apps.apple.com/app/id6822093767) | iOS 26 o posterior |
| Android | [Descargar APK](https://github.com/alandaitch/wiflash/releases/latest/download/wiflash-android.apk) · [Ver versiones](https://github.com/alandaitch/wiflash/releases) | Android 11 o posterior y cámara trasera |

### Cómo instalar el APK en Android

1. Descargá el APK desde el enlace de arriba en tu teléfono.
2. Abrí el archivo descargado. Si Android te lo pide, habilitá **Permitir desde esta fuente**.
3. Tocá **Instalar**. Abrí Wiflash y dale permiso para usar la cámara.

El APK incluye el lector de texto y puede convivir con la beta de Google Play.

### Por qué Android se descarga desde GitHub

Google Play pide una prueba cerrada con personas antes de habilitar la publicación de Wiflash. Mientras ese proceso sigue pendiente, podés instalar la app desde GitHub. [Requisitos de prueba de Google Play](https://support.google.com/googleplay/android-developer/answer/14151465?hl=es-419)

## Cómo funciona

1. Abrí Wiflash y apuntá al papel con el nombre de la red y la clave.
2. Tocá la sugerencia que aparece o sacá una foto para revisar y corregir los datos.
3. Tocá **Conectar** y confirmá la red en el diálogo del teléfono.

La lectura de texto funciona en el teléfono, incluso sin conexión. Wiflash no sube ni guarda las fotos.

<img src="Android/store/screenshots/es-419/phone-2-review.png" alt="Pantalla de revisión de la red en Android" width="240">

## Código

### iOS

Abrí [Wiflash.xcodeproj](WiFoto/Wiflash.xcodeproj/) en Xcode con el SDK de iOS 26 o posterior. Usá el esquema **Wiflash**. Para compilar en tu iPhone, configurá tu equipo de firma en **Signing & Capabilities**.

### Android

El proyecto está en [Android/](Android/). Necesitás JDK 17 y Android SDK 36.

```sh
cd Android
./gradlew testDebugUnitTest assembleDirect
```

Gradle genera el APK sin firmar en `Android/app/build/outputs/apk/direct/`.

Si encontrás un problema, indicá tu modelo de teléfono y versión del sistema. Omití el nombre y la clave de tu red. [Reportar un problema](https://github.com/alandaitch/wiflash/issues/new)
