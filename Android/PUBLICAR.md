# Publicar Wiflash en Google Play

Checklist para Play Console. Seguí los pasos en orden.

## Datos de la app

| Dato | Valor |
|---|---|
| Nombre | Wiflash |
| applicationId | `com.alandaitch.wiflash` (no se puede cambiar después de la primera subida) |
| Versión | 1.3 (versionCode 4) |
| Bundle firmado | `app/build/outputs/bundle/release/app-release.aab` |
| Clave de subida | `keystore/upload.jks`, alias `upload`. La contraseña está en `keystore.properties` |
| Certificado de subida (SHA-256) | `8F:D0:24:CE:77:12:11:65:A8:65:BE:D5:82:39:84:0C:7B:22:08:55:C8:4D:58:63:46:2C:76:C6:51:00:D6:01` |
| Política de privacidad | https://lundat.com/wiflash/privacy/ |
| Soporte (sitio web) | https://lundat.com/wiflash/support/ |
| Categoría | Herramientas (Tools) |
| Países | Todos |

## 0. Antes de empezar

- [ ] Guardá una copia de `keystore/upload.jks` y `keystore.properties` en un gestor de contraseñas. No los subas a git.
- [ ] Publicá la política de privacidad en https://lundat.com/wiflash/privacy/.
- [ ] Publicá la página de soporte en https://lundat.com/wiflash/support/.
- [ ] Prepará un correo de contacto público para la ficha.
- [ ] Generá el bundle desde la carpeta `Android`:

```sh
export JAVA_HOME="$HOME/Library/Java/JavaVirtualMachines/temurin17/Contents/Home"
./gradlew testDebugUnitTest bundleRelease assembleDebug
```

## 1. Crear la app

1. Entrá en Play Console > **Crear app**.
2. Nombre: **Wiflash**.
3. Idioma predeterminado: **Inglés (Estados Unidos) – en-US**.
4. Tipo: **App**. Precio: **Gratis**.
5. Aceptá las declaraciones de políticas y de leyes de exportación de EE. UU.
6. Tocá **Crear app**.

## 2. Play App Signing

1. Entrá en **Probar y lanzar > Configuración > Integridad de la app**.
2. Elegí **Usar una clave generada por Google** (recomendado).
3. La primera subida del AAB registra la clave de subida.
4. Verificá que el certificado de subida coincida con el SHA-256 de la tabla.
5. Si perdés la clave de subida, pedí un reinicio en esa misma pantalla. La clave de firma la guarda Google.

## 3. Contenido de la app

Entrá en **Política y programas > Contenido de la app**. Completá cada declaración:

- [ ] Política de privacidad: `https://lundat.com/wiflash/privacy/`
- [ ] Acceso a la app: toda la funcionalidad está disponible sin restricciones.
- [ ] Anuncios: no contiene anuncios.
- [ ] Clasificación de contenido: ver `store/content-rating.md`.
- [ ] Público objetivo: 18 años o más.
- [ ] App de noticias: no.
- [ ] Seguridad de los datos: ver `store/data-safety.md`. Respuesta: no recopila ni comparte datos.
- [ ] App gubernamental: no.
- [ ] Funciones financieras: ninguna.
- [ ] Salud: ninguna.
- [ ] ID de publicidad: no lo usa.

## 4. Ficha de Play Store

Entrá en **Crecer usuarios > Presencia en Play Store > Ficha principal**.

1. Cargá los textos de `store/listings/en-US/`:
   - `title.txt` → Nombre de la app (máx. 30).
   - `short-description.txt` → Descripción breve (máx. 80).
   - `full-description.txt` → Descripción completa (máx. 4000).
2. Ícono: `store/graphics/icon-512.png` (512 × 512).
3. Gráfico destacado: `store/graphics/feature-graphic-en.png` (1024 × 500).
4. Capturas de teléfono: `store/screenshots/en-US/` (3 capturas, 1080 × 1920).
5. Agregá traducciones con **Administrar traducciones > Agregar tus propias traducciones**:

| Idioma en Play | Textos | Gráfico destacado | Capturas |
|---|---|---|---|
| Español (Latinoamérica) – es-419 | `store/listings/es-419/` | `feature-graphic-es.png` | `store/screenshots/es-419/` |
| Español (España) – es-ES | `store/listings/es-419/` | `feature-graphic-es.png` | `store/screenshots/es-419/` |
| Español (Estados Unidos) – es-US | `store/listings/es-419/` | `feature-graphic-es.png` | `store/screenshots/es-419/` |
| Portugués (Brasil) – pt-BR | `store/listings/pt-BR/` | `feature-graphic-pt-BR.png` | `store/screenshots/pt-BR/` |
| Francés – fr-FR | `store/listings/fr-FR/` | `feature-graphic-fr.png` | `store/screenshots/fr-FR/` |
| Alemán – de-DE | `store/listings/de-DE/` | `feature-graphic-de.png` | `store/screenshots/de-DE/` |
| Italiano – it-IT | `store/listings/it-IT/` | `feature-graphic-it.png` | `store/screenshots/it-IT/` |

6. En **Configuración de la tienda**: categoría **Herramientas**, correo de contacto, sitio web `https://lundat.com/wiflash/support/`.

## 5. Prueba interna

1. Entrá en **Probar y lanzar > Pruebas > Prueba interna**.
2. Creá una lista de testers con tu correo.
3. Tocá **Crear versión nueva**.
4. Subí `app/build/outputs/bundle/release/app-release.aab`.
5. Nombre de la versión: `1.0 (1)`.
6. Notas de la versión: `store/listings/<idioma>/release-notes.txt`.
7. Tocá **Siguiente > Guardar y publicar**.
8. Abrí el enlace de participación en un teléfono real e instalá desde Play.
9. Probá en el teléfono:
   - [ ] La app abre en la cámara y no pide nada más que la cámara.
   - [ ] La lectura en vivo muestra "Found a network" con un papel con etiquetas.
   - [ ] El disparador saca la foto y muestra la tarjeta editable.
   - [ ] "Connect" abre el diálogo "Save this network?" y conecta a una red real.
   - [ ] Una contraseña incorrecta vuelve a la tarjeta con un mensaje claro.
   - [ ] La app no se cierra sola después de conectar.
   - [ ] En un teléfono con Gemini Nano (Pixel 9 o superior, Galaxy S26, etc.): la tarjeta dice "Read with Gemini Nano, offline".
   - [ ] En ese teléfono, revisá con `adb logcat -s Wiflash` que diga `Gemini Nano: READY`.
10. Revisá el **Informe previo al lanzamiento** de Play Console.

## 6. Prueba cerrada (cuentas personales nuevas)

Aplicá este paso si tu cuenta de desarrollador es **personal** y la creaste **después del 13 de noviembre de 2023**.

1. Entrá en **Probar y lanzar > Pruebas > Prueba cerrada > Crear pista**.
2. Agregá **al menos 12 testers** con una lista de correos o un Grupo de Google.
3. Subí el mismo AAB o promové la versión de la prueba interna.
4. Pedí a cada tester que acepte la invitación con el enlace de participación.
5. Mantené a los 12 testers inscriptos **14 días seguidos**. Si alguien sale, sus días vuelven a contar desde cero.
6. Después de los 14 días, entrá en **Panel > Solicitar acceso a producción**.
7. Respondé las tres secciones: la prueba cerrada, la app y la preparación para producción.
8. Esperá la respuesta de Google. Suele tardar unos 7 días.

Si la cuenta es de organización, saltá este paso.

## 7. Producción

1. Entrá en **Probar y lanzar > Producción > Países y regiones**. Agregá **todos los países**.
2. Tocá **Crear versión nueva** o promové la versión probada.
3. Usá el mismo AAB y las mismas notas de la versión.
4. Elegí un lanzamiento por etapas (por ejemplo, 20 %) si querés limitar el riesgo.
5. Entrá en **Resumen de la publicación** y tocá **Enviar cambios a revisión**.
6. Cuando Google apruebe, la app aparece en Play.

## 8. Próximas versiones

1. Subí `versionCode` y `versionName` en `app/build.gradle.kts`.
2. Corré `./gradlew testDebugUnitTest bundleRelease`.
3. Subí el AAB nuevo a prueba interna y después a producción.

## Notas técnicas para la revisión

- La app no tiene permiso de internet. Lee todo en el teléfono.
- Gemini Nano (ML Kit GenAI Prompt API, beta) funciona solo en teléfonos compatibles. En el resto, la app lee con reglas.
- La app usa el diálogo del sistema `Settings.ACTION_WIFI_ADD_NETWORKS` (Android 11+).
- Desde la 1.3, al tocar Conectar pide una vez por sesión la ubicación precisa (`ACCESS_FINE_LOCATION`), porque Android solo muestra las redes cercanas con ese permiso. La usa para encontrar el nombre real aunque cambien las mayúsculas, los acentos o los espacios. Si el usuario dice que no, conecta con el nombre tal cual. La lista no se guarda ni sale del teléfono (no hay internet).
- Las librerías nativas están alineadas a 16 KB.
