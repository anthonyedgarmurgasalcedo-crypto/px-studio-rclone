# MURGA TV — Android TV

Aplicación Android nativa para televisores Android TV, diseñada para Android 9 / API 28 (Sony Bravia XBR-55X805G). Versión 1.0.3.

## Funciones
- Navegación horizontal mediante mando D-pad, con retorno entre menú lateral y cuadrícula.\n- Banner horizontal para el lanzador Android TV.
- TV en vivo global y catálogo de canales de Perú.
- Películas y series de catálogos VOD gratuitos.
- Reproductor Media3/ExoPlayer: HLS, DASH y archivos progresivos compatibles.
- Cabeceras HTTP de stream M3U (User-Agent, Referer, Cookie y otras admitidas).
- Caché persistente de catálogos y actualización automática con ventana de seis horas.
- Búsqueda, favoritos y conservación de cabeceras al guardar favoritos.
- Lectura de año, calificación, sinopsis, nivel y licencia declarados en M3U.
- Fichas extendidas para recursos de Internet Archive (descripción, autoría, fecha, temas y licencia cuando están disponibles).
- Miniaturas y carátulas remotas cuando la lista ofrece una URL de imagen.
- Agrupación de episodios por serie a partir de group-title.

## Fuentes
- Nexonic IPTV: https://github.com/nexonic-technologies/nexonic-iptv — listas globales, Perú y VOD de Internet Archive.
- IPTV-org: https://github.com/iptv-org/iptv — listas comunitarias globales y Perú.

MURGA TV no aloja ni retransmite streams. Las listas comunitarias contienen enlaces de terceros y su disponibilidad varía. Una etiqueta de licencia en una playlist no sustituye la verificación de derechos del material ni garantiza su disponibilidad en cada país. El usuario debe utilizar contenido cuya visualización esté autorizada.

## Guía de programación
La integración EPG no está incluida aún. La lista pública de guías comunitarias consultada no mostraba una guía específica de Perú al 29 de diciembre de 2026; se añadirá cuando haya una fuente XMLTV verificable y con cobertura pertinente.

## Construcción y pruebas
GitHub Actions compila el APK con Java 17, Gradle 8.9 y Android SDK 35. Ejecuta pruebas unitarias, comprueba los metadatos del paquete y arranca la aplicación en un emulador Android 9 (API 28). Los artefactos de APK y los informes JUnit se publican por 30 días.

La compilación de depuración usa firma de desarrollo. Antes de una publicación distribuible definitiva se requiere configurar una clave de firma propia y probar reproducción de streams reales en el Sony Bravia.
