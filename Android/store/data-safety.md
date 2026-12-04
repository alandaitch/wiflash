# Seguridad de los datos (Data safety): borrador

Completá este formulario en Play Console > Política y programas > Contenido de la app > Seguridad de los datos.

## Respuestas

| Pregunta | Respuesta |
|---|---|
| ¿La app recopila o comparte alguno de los tipos de datos del usuario requeridos? | **No** |

Con esa respuesta Play salta el resto del formulario. La ficha muestra:

- "No se recopilan datos" / "No data collected".
- "No se comparten datos con terceros" / "No data shared with third parties".

## Fundamento

Revisá estos puntos antes de enviar. Si alguno cambia, cambiá la respuesta.

1. La cámara se procesa en el teléfono. ML Kit lee el texto con un modelo incluido en la app.
2. Gemini Nano corre en el teléfono, dentro del servicio AICore de Android.
3. La app no guarda fotos. La imagen vive en memoria hasta volver a la cámara.
4. La red y la contraseña van al diálogo del sistema. Android las guarda como red WiFi del usuario. El desarrollador nunca las recibe.
5. La app no tiene permiso de internet. El manifiesto lo quita con `tools:node="remove"`.
6. ML Kit intenta enviar diagnósticos a Google. Sin permiso de internet, el envío falla. Se verificó en el emulador: el envío termina con `EPERM`.
7. No hay cuentas, anuncios, analytics ni reporte de errores de terceros.
8. La app no usa el ID de publicidad. El manifiesto final no declara `AD_ID`.
9. Desde la 1.3 pide ubicación precisa al tocar Conectar, solo porque Android la exige para listar las redes WiFi cercanas. La lista se usa en el momento para encontrar el nombre real de la red. No se guarda ni sale del teléfono.

Play define "recopilar" como enviar datos fuera del teléfono. Nada sale del teléfono. Por eso la respuesta es "No".

## Si en el futuro agregás internet

Si devolvés el permiso de internet, ML Kit envía diagnósticos. Declaralos así:

| Tipo de dato | Recopilado | Compartido | Uso | Opcional |
|---|---|---|---|---|
| Información y rendimiento de la app > Diagnóstico | Sí | No | Estadísticas y análisis | No |
| Dispositivo u otros identificadores | Sí | No | Estadísticas y análisis | No |

Marcá también: "Los datos se encriptan en tránsito" (ML Kit usa HTTPS).
Fuente: https://developers.google.com/ml-kit/android-data-disclosure

## Política de privacidad

- URL: https://lundat.com/wiflash/privacy/
- Publicala antes de enviar la app a revisión. Debe decir lo mismo que este formulario.
