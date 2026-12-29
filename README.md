# MURGA TV — Android TV

Aplicación Android nativa para televisores Android TV, preparada para Android 9 / API 28 (incluida la Sony Bravia XBR-55X805G). Versión **1.1.0**.

## Secciones y catálogo ampliado

- **TV EN VIVO:** Nexonic Verified, Nexonic Global, IPTV-org y Free-TV.
- **LATINOAMÉRICA:** catálogo en español más listas por país de Argentina, Bolivia, Brasil, Chile, Colombia, Ecuador, México, Perú, Uruguay y Venezuela.
- **PERÚ:** listas específicas de Perú de Nexonic e IPTV-org.
- **NOTICIAS, DEPORTES, DOCUMENTALES y MÚSICA:** feeds propios en español y/o verificados de Nexonic.
- **PELÍCULAS y SERIES:** catálogos VOD de Nexonic señalados como cine/series de dominio público o con licencias abiertas.
- **KIDS 🌈:** M3U infantiles, familiares y educación; además, accesos destacados a las páginas oficiales de Plim Plim, Aprende Peque con Isa, Daddy Roma/Kids Roma Show y Blippi & Meekah.
- **FAVORITOS:** guardados localmente en el televisor.

El catálogo se deduplica por URL de stream. Cada fuente se actualiza por separado, hasta cuatro en paralelo, y conserva su última copia válida si una URL de catálogo falla. Se muestra primero la caché para que cambiar de sección no deje la pantalla vacía durante la descarga. Las listas se actualizan automáticamente cada seis horas y también pueden actualizarse manualmente.

Los feeds cambian con el tiempo. Los recuentos publicados por los repositorios son orientativos y pueden incluir duplicados entre listas. La aplicación combina y deduplica URLs; **el número descargado no equivale al número de canales que reproducen correctamente en Perú**.

## Reproducción

- Media3 / ExoPlayer para HLS, DASH y archivos progresivos compatibles.
- Reenvío de cabeceras M3U: User-Agent, Referer, Origin, Cookie y cabeceras adicionales admitidas.
- Mensaje de error comprensible y acción para reintentar o volver a la lista.
- Miniaturas remotas para canales que las proporcionan.
- Navegación con mando D-pad, menú lateral desplazable, búsqueda por nombre, grupo, país, idioma y fuente.
- Tarjetas específicas con arte visual para los accesos infantiles oficiales.

Un canal puede aparecer en una lista y aun así no reproducir: el emisor puede cambiar la URL, restringir territorio, desconectar el stream o usar un formato no soportado. La app no promete disponibilidad permanente de canales externos.

## Protección publicitaria en MURGA TV 1.2.0

La aplicación incorpora un control **ANTI-ANUNCIOS: ON/OFF** para el reproductor interno. Al estar activado, Media3 consulta una lista de dominios publicitarios conocidos antes de abrir cada solicitud HTTP/HTTPS de manifiestos y segmentos. Incluye una pequeña lista local inicial y actualiza en segundo plano reglas de dominios simples desde el [AdGuard DNS Filter](https://github.com/AdguardTeam/AdGuardSDNSFilter), conservando la última lista válida si la descarga falla. Solo se interpretan reglas de bloqueo de dominio completo; no se ejecutan filtros CSS, scripts, expresiones regulares ni reglas cosméticas.

**Alcance y límites:** funciona solo en la reproducción interna de MURGA TV. No instala VPN, no cambia DNS del televisor ni filtra el resto de aplicaciones. No puede eliminar anuncios insertados en el mismo flujo o segmento del canal (publicidad server-side), y no modifica YouTube ni los enlaces Kids que se abren fuera de MURGA TV. Un canal puede depender legítimamente de un dominio compartido incluido en la lista; por eso se puede desactivar desde el botón de la cabecera y volver a abrir el canal. El ajuste queda guardado en el televisor y se aplica a la siguiente reproducción.

El filtro de AdGuard se descarga como datos desde el proyecto upstream; no se empaqueta una copia de su lista dentro del APK. La compatibilidad exacta de la lista y los falsos positivos dependen de sus mantenedores y de los dominios de cada emisor. La lista de dominios por sí sola no puede distinguir un anuncio de un segmento legítimo servido desde el mismo host.

## Control desde iPhone

El televisor sirve una página web local en el puerto 8765. En el TV abre **CONTROL MÓVIL**, usa el iPhone conectado a la misma Wi-Fi, abre la dirección que aparece en pantalla e introduce el PIN de seis dígitos. El mando permite cambiar entre las once secciones, buscar/seleccionar canales, pausar, continuar, detener y ajustar volumen. Los comandos se autentican con un token de emparejamiento; cinco intentos erróneos de PIN activan un bloqueo temporal.

Este mando controla MURGA TV, no las aplicaciones externas abiertas por los accesos Kids.

## Kids, publicidad y supervisión

Los accesos de Plim Plim, Aprende Peque con Isa, Daddy Roma y Blippi apuntan a páginas/canales de sus titulares; la aplicación no copia ni aloja sus episodios. Los enlaces de YouTube pueden mostrar anuncios en cuentas gratuitas y algunos servicios pueden requerir una suscripción. La protección publicitaria descrita arriba no afecta estos enlaces externos: MURGA TV no bloquea los anuncios de YouTube ni de páginas o aplicaciones ajenas.

Los feeds por categoría infantil/familiar son listas externas. Una etiqueta “Kids”, “Family” o “Education” no reemplaza la revisión del contenido por un adulto. Se recomienda supervisión adulta antes de dejar una emisión reproduciéndose.

## Fuentes

- Nexonic IPTV: https://github.com/nexonic-technologies/nexonic-iptv — listas por país, idioma y categoría, una lista de canales verificados y listas VOD; su proyecto declara comprobaciones automáticas de streams.
- IPTV-org: https://github.com/iptv-org/iptv — base comunitaria de canales públicos, listas por país y por categorías/idioma.
- Free-TV/IPTV: https://github.com/Free-TV/IPTV — el proyecto declara una política de calidad sobre cantidad y limita su lista a canales gratuitos proporcionados oficialmente.

MURGA TV no aloja ni retransmite archivos de vídeo. El repositorio IPTV-org advierte que sus listas contienen URLs enviadas por usuarios y que no controla los destinos. La presencia de una URL, una lista pública o un campo \`license\` no concede por sí sola permiso para redistribuir una señal; los derechos y restricciones territoriales siguen dependiendo de cada emisor.

## EPG

No se incluye una guía de programación inventada. La integración EPG queda pendiente de una fuente XMLTV fiable con cobertura útil para Perú y sin claves o suscripciones de pago.

## Pruebas y límites

GitHub Actions usa Java 17, Gradle 8.9 y Android SDK 35, ejecuta pruebas unitarias, verifica \`applicationId\`, \`minSdk 23\` y \`targetSdk 28\`, y arranca un emulador Android 9 / API 28 con imagen Google APIs. Las pruebas instrumentadas comprueban el primer fotograma de muestras públicas HLS, DASH y MP4, además del emparejamiento y las órdenes básicas del mando local.

Las pruebas con muestras técnicas validan el motor Media3, no todos los streams del catálogo ni la recepción real de canales de Perú. **La certificación final de la Sony Bravia XBR-55X805G requiere probar el APK en el televisor físico y comprobar los streams que realmente ves desde tu red.**

El APK de CI se firma en modo debug. Antes de una publicación estable y actualizable hace falta una clave de firma permanente protegida fuera del repositorio.
