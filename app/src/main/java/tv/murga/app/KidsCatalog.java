package tv.murga.app;

import java.util.ArrayList;
import java.util.List;

/** Curated shortcuts to official children-content publishers.
 * This class deliberately stores publisher pages, not ripped streams or unofficial mirrors.
 */
public final class KidsCatalog {
    private KidsCatalog() {}

    public static List<Channel> build() {
        ArrayList<Channel> items = new ArrayList<>();
        items.add(item("🌈 Plim Plim · Canal 24/7", "MÚSICA Y HÁBITOS",
                "La web oficial anuncia un canal lineal 24/7 para Latinoamérica. Desde Perú puedes consultar allí las opciones de TV y VOD; esta página no expone una URL HLS pública para reproducirla directamente dentro de MURGA TV.",
                "https://www.plimplim.tv/es/canal-de-tv/",
                "https://www.plimplim.tv/es/canal-de-tv/"));
        items.add(item("🎵 Plim Plim · Videos oficiales", "CANCIONES Y ANIMACIÓN",
                "Canal oficial de Plim Plim. Al abrirlo se utiliza YouTube; la plataforma puede mostrar anuncios salvo que la cuenta tenga una modalidad sin anuncios.",
                "https://www.youtube.com/@elcanaldePlimPlim",
                "https://spiritum.tv/es/plim-plim"));
        items.add(item("🧸 Aprende Peque con Isa", "PRIMERAS PALABRAS",
                "Contenido en español para los primeros años, con canciones, juego y lenguaje. Su web oficial describe videos gratuitos de 30–60 minutos y enlaza a su canal de videos; la reproducción de YouTube puede incluir anuncios.",
                "https://www.aprendepeque.com/",
                "https://www.aprendepeque.com/"));
        items.add(item("🚗 Daddy Roma · Kids Roma Show", "JUEGOS EN FAMILIA",
                "Canal oficial verificado Kids Roma Show: historias, juegos, números y hábitos con Roma, Diana y su familia. Se abre en YouTube; los anuncios dependen de esa plataforma.",
                "https://www.youtube.com/@KidsRomaShow",
                "https://www.youtube.com/@KidsRomaShow"));
        items.add(item("🧭 Blippi & Meekah", "EXPLORAR Y APRENDER",
                "Web oficial de Blippi: reúne sus opciones para ver episodios y aventuras. La web deriva a plataformas como YouTube, Netflix y Prime Video; la disponibilidad y los anuncios dependen de cada servicio.",
                "https://www.blippi.com/watch",
                "https://www.blippi.com/faqs"));
        return items;
    }

    private static Channel item(String name, String group, String description, String url, String sourceUrl) {
        Channel c = new Channel();
        c.name = name;
        c.group = group;
        c.plot = description;
        c.url = url;
        c.sourceUrl = sourceUrl;
        c.source = "Enlace oficial";
        c.kind = "kids_external";
        c.license = "Acceso al emisor oficial; el contenido sigue protegido por su titular";
        c.tier = "Enlace verificado del titular";
        return c;
    }
}
