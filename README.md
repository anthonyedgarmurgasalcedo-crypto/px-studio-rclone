# MURGA TV — Android TV

Aplicación Android nativa para televisores Android TV, preparada para Android 9 / API 28, incluida la Sony Bravia XBR-55X805G. Versión **1.2.0**.

## Catálogo ampliado

La aplicación organiza las listas públicas en **17 secciones**:

1. **TV EN VIVO:** catálogo global, canales marcados como verificados por Nexonic, IPTV-org y Free-TV.
2. **LATINOAMÉRICA:** feeds por idioma y región, más listas por país para Argentina, Bolivia, Brasil, Chile, Colombia, Costa Rica, Cuba, Ecuador, El Salvador, Guatemala, Honduras, México, Nicaragua, Panamá, Paraguay, Perú, Puerto Rico, República Dominicana, Uruguay y Venezuela.
3. **PERÚ:** fuentes nacionales de Nexonic e IPTV-org, además del catálogo localizado en español.
4. **NOTICIAS:** listas de noticias de ambas fuentes.
5. **DEPORTES:** canales deportivos de ambas fuentes.
6. **ENTRETENIMIENTO:** entretenimiento, cultura, estilo de vida, negocios, comedia, clásicos, cocina y viajes.
7. **EDUCACIÓN:** educación y ciencia.
8. **PELÍCULAS:** VOD abierto y canales lineales dedicados al cine.
9. **SERIES:** catálogo VOD de series.
10. **DOCUMENTALES:** documentales y ciencia.
11. **ANIMACIÓN GENERAL:** señales y videos de animación de distintas edades; no equivale a una selección preescolar.
12. **MÚSICA:** señales musicales.
13. **RADIO:** radios del Perú y catálogo internacional de radio.
14. **4K / HD:** listas etiquetadas por los proveedores como 4K, 1080p y 720p.
15. **CINE Y VIDEO ABIERTO:** catálogo de medios con metadatos de origen/licencia cuando están disponibles.
16. **KIDS 🌈:** listas infantiles/familiares/educativas y accesos destacados a los emisores oficiales de Plim Plim, Aprende Peque con Isa, Daddy Roma / Kids Roma Show y Blippi.
17. **FAVORITOS:** guardados localmente en el televisor.

Las listas se descargan de forma independiente, hasta seis fuentes en paralelo, se deduplican por URL y conservan la última copia válida si una fuente deja de responder. La app muestra primero la caché para no dejar la pantalla vacía mientras refresca y vuelve a comprobar las fuentes cada seis horas, además de permitir actualización manual.

Los catálogos son dinámicos y sus recuentos se solapan. El repositorio de origen puede añadir, quitar o corregir señales sin actualizar el APK. **No existe una cifra estática que garantice todos los canales disponibles o reproducibles**: una URL puede estar repetida, temporalmente caída, limitada por territorio o modificada por su titular. Los listados 4K/HD reflejan la etiqueta de origen, no garantizan que la señal conserve esa resolución en el televisor.

## Reproductor y navegación

- Media3 / ExoPlayer para HLS, DASH y archivos progresivos compatibles.
- Respeto de cabeceras incluidas en M3U, como User-Agent, Referer, Origin y Cookie.
- Mensaje de error comprensible con opciones para reintentar o regresar.
- Miniaturas remotas cuando el proveedor las publica.
- Navegación con control D-pad, menú lateral desplazable y búsqueda por nombre, grupo, país, idioma y fuente.
- Los streams de radio se mantienen en una sección separada de TV y VOD.
- Los medios abiertos muestran los metadatos declarados por la fuente cuando estos existen.

Un canal listado no necesariamente reproducirá: el emisor puede cambiar la URL, exigir una cabecera, restringir territorio, desconectar el stream o usar un códec no compatible con la versión Android/televisor. La app no promete disponibilidad permanente.

## Control desde iPhone

El televisor sirve una página web local en el puerto 8765. En MURGA TV abre **CONTROL MÓVIL**, conecta el iPhone a la misma Wi-Fi, abre en Safari la dirección que aparece en pantalla e introduce el PIN de seis dígitos. El mando permite recorrer las 17 secciones, buscar y seleccionar canales, pausar, continuar, detener y ajustar volumen. Los comandos requieren un token de emparejamiento; cinco PIN incorrectos generan un bloqueo temporal.

Este mando controla MURGA TV, no las aplicaciones externas abiertas desde accesos Kids.

## Kids, anuncios y supervisión

Los accesos de Plim Plim, Aprende Peque con Isa, Daddy Roma / Kids Roma Show y Blippi llevan a páginas o canales de sus titulares; la aplicación no copia, descarga ni aloja sus episodios. YouTube y otras plataformas pueden mostrar anuncios, y algunos servicios pueden requerir cuenta o suscripción. MURGA TV **no elimina ni bloquea anuncios**.

Las categorías Kids, Family y Education son listas externas y no equivalen a una clasificación de edad. La sección Animación General puede incluir contenido para edades mayores. Se recomienda que un adulto revise la selección antes de dejar una emisión reproduciéndose.

## Fuentes y derechos

- Nexonic IPTV: https://github.com/nexonic-technologies/nexonic-iptv — listas por país, idioma, categoría, calidad, VOD, radio y medios abiertos. El proyecto declara comprobaciones automáticas de streams.
- IPTV-org: https://github.com/iptv-org/iptv — base comunitaria de URLs públicas por país, idioma y categoría.
- Free-TV/IPTV: https://github.com/Free-TV/IPTV — el proyecto declara priorizar calidad y canales gratuitos puestos a disposición oficialmente.

MURGA TV es un reproductor y organizador de listas; no aloja ni retransmite los videos. IPTV-org advierte que sus listas contienen URLs enviadas por colaboradores y que no controla los destinos. La presencia de una URL, una lista pública o un campo de licencia **no concede por sí solo permiso para redistribuir una señal**. Los derechos, anuncios, condiciones de uso y restricciones territoriales dependen del titular de cada contenido. Se deben utilizar únicamente señales que el usuario esté autorizado a ver.

## EPG

No se inventa una guía de programación. La integración EPG queda pendiente de una fuente XMLTV fiable, con cobertura útil para Perú y sin claves o suscripciones de pago.

## Pruebas y límites

GitHub Actions utiliza Java 17, Gradle 8.9 y Android SDK 35. Ejecuta pruebas unitarias, verifica applicationId, minSdk 23, targetSdk 28 y actividad de inicio, y genera el APK. El smoke test usa un emulador Android 9 / API 28 para comprobar muestras públicas HLS, DASH y MP4, además de emparejamiento y órdenes básicas del mando local.

Las muestras técnicas verifican el motor de reproducción; no prueban todos los canales del catálogo. **La certificación de la Sony Bravia XBR-55X805G requiere instalar y probar la app en ese televisor físico y comprobar los streams desde tu conexión.**

El APK generado por CI se firma en modo debug. Para una publicación estable que se actualice encima de cualquier instalación anterior se requiere una clave de firma permanente, protegida fuera del repositorio.
