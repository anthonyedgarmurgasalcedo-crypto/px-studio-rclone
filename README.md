# MURGA TV — Android TV

Aplicación Android nativa para televisores Android TV, preparada para Android 9 / API 28 (Sony Bravia XBR-55X805G). Versión inicial 1.0.0.

## Incluido
- Navegación por mando D-pad y diseño horizontal para TV.
- Catálogos M3U: TV en vivo global, canales de Perú, películas y series.
- Reproductor Media3/ExoPlayer con soporte HLS, DASH y formatos progresivos compatibles.
- Caché local de listas para consultar el catálogo previamente descargado.
- Actualización de fuentes desde la interfaz.
- Búsqueda por título, grupo y país.
- Favoritos persistentes.
- Lectura de metadatos M3U: año, calificación, sinopsis, fuente, licencia y nivel declarados.

## Fuentes
- Nexonic IPTV: `https://github.com/nexonic-technologies/nexonic-iptv` — listas globales y VOD.
- IPTV-org: `https://github.com/iptv-org/iptv` — listas comunitarias globales y Perú.

MURGA TV no aloja, retransmite ni garantiza los streams. Los catálogos comunitarios pueden contener enlaces que cambian, dejan de funcionar o están restringidos por región. La presencia de una URL o una etiqueta de verificación no prueba que exista autorización para retransmitir el contenido. El usuario debe utilizar únicamente señales y obras cuya visualización esté autorizada en su jurisdicción.

## Construcción automática
El workflow de GitHub Actions ejecuta pruebas unitarias y genera `app/build/outputs/apk/debug/app-debug.apk`. El APK se publica como artefacto de la ejecución durante 30 días. No se necesita un ordenador local con Android SDK.

## Estado de validación
Esta primera compilación es una versión funcional inicial del cliente IPTV, no una certificación de reproducción de cada stream ni una prueba física en el televisor Sony. Las fuentes remotas dependen de terceros. La guía EPG completa, imágenes de carátulas y metadatos enriquecidos externos quedan para una siguiente iteración.
