# MURGA TV — Android TV

Aplicación Android nativa para televisores Android TV, preparada para Android 9 / API 28 (Sony Bravia XBR-55X805G). Versión 1.0.4.

## Funciones
- Navegación con mando D-pad; cuadrícula adaptada a la sección.
- Banner de lanzamiento para Android TV.
- TV en vivo global y catálogo de canales de Perú.
- Películas y series desde catálogos públicos de terceros.
- Reproductor Media3/ExoPlayer con soporte para HLS, DASH y archivos progresivos compatibles.
- Lectura de cabeceras de stream M3U (User-Agent, Referer, Cookie y otras admitidas).
- Caché persistente de catálogos con actualización automática y actualización manual.
- Búsqueda, favoritos y miniaturas remotas.
- Lectura de año, calificación, sinopsis y licencia declarados en M3U.
- Sección **Kids** con accesos a páginas/canales oficiales de Plim Plim, Aprende Peque con Isa, Kids Roma Show y Blippi.
- **Control desde iPhone:** el televisor sirve una página web local en la misma Wi-Fi. Se empareja con un PIN temporal de 6 dígitos; permite cambiar sección, buscar/seleccionar canales, reproducir, pausar, reanudar, detener y ajustar volumen.

## Importante sobre Kids y los anuncios
MURGA TV no descarga, copia ni vuelve a publicar los episodios de esos titulares: abre sus canales o páginas oficiales. Un enlace a YouTube puede mostrar publicidad en una cuenta gratuita; algunos servicios pueden requerir suscripción. La aplicación no elimina ni bloquea anuncios y no etiqueta estos accesos como “sin anuncios”. La disponibilidad de cada emisor puede variar por país y plataforma. No se integran streams infantiles de terceros sin fuente legítima y estable.

## Fuentes de catálogos
- Nexonic IPTV: https://github.com/nexonic-technologies/nexonic-iptv — listas globales, Perú y VOD.
- IPTV-org: https://github.com/iptv-org/iptv — listas comunitarias globales y Perú.

MURGA TV no aloja ni retransmite los streams de estos catálogos. La disponibilidad puede cambiar, algunos enlaces pueden no responder y los derechos dependen del emisor. Una etiqueta de licencia en una lista no es por sí sola una autorización para redistribuir contenido.

## EPG
No se incluye una guía de programación inventada. La integración EPG deberá esperar una fuente XMLTV con cobertura de Perú que pueda verificarse.

## Pruebas
GitHub Actions compila con Java 17, Gradle 8.9 y Android SDK 35, ejecuta pruebas unitarias, verifica los metadatos del APK y arranca un emulador Android 9/API28. Las pruebas instrumentadas de Media3 esperan el primer fotograma real de una muestra pública HLS y un MP4 progresivo. Esas pruebas validan el motor de reproducción sobre Android 9; **no certifican todos los enlaces de IPTV de terceros ni sustituyen una prueba física en el Sony Bravia**.

El APK de CI se firma en modo debug. Antes de una publicación estable y actualizable es necesario usar una clave de firma permanente protegida fuera del repositorio.
