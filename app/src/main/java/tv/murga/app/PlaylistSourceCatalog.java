package tv.murga.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Expanded public playlist catalogue. Feeds are independently fetched and cached. */
final class PlaylistSourceCatalog {
    static final class Source {
        final String url;
        final String label;
        final String kind;

        Source(String url, String label, String kind) {
            this.url = url;
            this.label = label;
            this.kind = kind;
        }
    }

    private static final String NEXONIC = "https://nexonic-technologies.github.io/nexonic-iptv/playlists/";
    private static final String IPTV_ORG = "https://iptv-org.github.io/iptv/";
    private static final String IPTV_ORG_ES = IPTV_ORG + "locales/es/";

    private PlaylistSourceCatalog() {}

    static List<Source> sources(String section) {
        ArrayList<Source> result = new ArrayList<>();
        switch (section) {
            case "live":
                add(result, NEXONIC + "verified.m3u", "Nexonic · Verificados", "live");
                add(result, NEXONIC + "all.m3u", "Nexonic · Global", "live");
                add(result, IPTV_ORG + "index.m3u", "IPTV-org · Global", "live");
                add(result, "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8",
                        "Free-TV · Canales gratuitos oficiales", "live");
                break;

            case "latam":
                add(result, NEXONIC + "languages/es.m3u", "Nexonic · Español", "live");
                add(result, IPTV_ORG_ES + "languages/spa.m3u", "IPTV-org · Idioma español", "live");
                add(result, IPTV_ORG_ES + "regions/southam.m3u", "IPTV-org · Sudamérica", "live");
                country(result, "ar", "Argentina");
                country(result, "bo", "Bolivia");
                country(result, "br", "Brasil");
                country(result, "cl", "Chile");
                country(result, "co", "Colombia");
                country(result, "cr", "Costa Rica");
                country(result, "cu", "Cuba");
                country(result, "do", "República Dominicana");
                country(result, "ec", "Ecuador");
                country(result, "sv", "El Salvador");
                country(result, "gt", "Guatemala");
                country(result, "hn", "Honduras");
                country(result, "mx", "México");
                country(result, "ni", "Nicaragua");
                country(result, "pa", "Panamá");
                country(result, "py", "Paraguay");
                country(result, "pe", "Perú");
                country(result, "pr", "Puerto Rico");
                country(result, "uy", "Uruguay");
                country(result, "ve", "Venezuela");
                break;

            case "peru":
                country(result, "pe", "Perú");
                add(result, IPTV_ORG + "countries/pe.m3u", "IPTV-org · Perú", "live");
                add(result, IPTV_ORG_ES + "countries/pe.m3u", "IPTV-org · Perú (catálogo español)", "live");
                break;

            case "news":
                add(result, NEXONIC + "categories/news.m3u", "Nexonic · Noticias", "live");
                add(result, IPTV_ORG_ES + "categories/news.m3u", "IPTV-org · Noticias en español", "live");
                break;

            case "sports":
                add(result, NEXONIC + "categories/sports.m3u", "Nexonic · Deportes", "live");
                add(result, IPTV_ORG_ES + "categories/sports.m3u", "IPTV-org · Deportes en español", "live");
                break;

            case "entertainment":
                add(result, NEXONIC + "categories/entertainment.m3u", "Nexonic · Entretenimiento", "live");
                add(result, NEXONIC + "categories/culture.m3u", "Nexonic · Cultura", "live");
                add(result, NEXONIC + "categories/lifestyle.m3u", "Nexonic · Estilo de vida", "live");
                add(result, NEXONIC + "categories/business.m3u", "Nexonic · Negocios", "live");
                add(result, IPTV_ORG_ES + "categories/entertainment.m3u", "IPTV-org · Entretenimiento", "live");
                add(result, IPTV_ORG_ES + "categories/culture.m3u", "IPTV-org · Cultura", "live");
                add(result, IPTV_ORG_ES + "categories/comedy.m3u", "IPTV-org · Comedia", "live");
                add(result, IPTV_ORG_ES + "categories/classic.m3u", "IPTV-org · Clásicos", "live");
                add(result, IPTV_ORG_ES + "categories/cooking.m3u", "IPTV-org · Cocina", "live");
                add(result, IPTV_ORG_ES + "categories/travel.m3u", "IPTV-org · Viajes", "live");
                break;

            case "education":
                add(result, NEXONIC + "categories/education.m3u", "Nexonic · Educación", "live");
                add(result, NEXONIC + "categories/science.m3u", "Nexonic · Ciencia", "live");
                add(result, IPTV_ORG_ES + "categories/education.m3u", "IPTV-org · Educación en español", "live");
                add(result, IPTV_ORG_ES + "categories/science.m3u", "IPTV-org · Ciencia en español", "live");
                break;

            case "movies":
                add(result, NEXONIC + "vod/movies.m3u", "Nexonic · Películas VOD abiertas", "movies");
                add(result, IPTV_ORG_ES + "categories/movies.m3u", "IPTV-org · Canales de películas", "live");
                break;

            case "series":
                add(result, NEXONIC + "vod/series.m3u", "Nexonic · Series VOD abiertas", "series");
                break;

            case "documentary":
                add(result, NEXONIC + "categories/documentary.m3u", "Nexonic · Documentales", "live");
                add(result, IPTV_ORG_ES + "categories/documentary.m3u", "IPTV-org · Documentales en español", "live");
                add(result, NEXONIC + "categories/science.m3u", "Nexonic · Ciencia", "live");
                break;

            case "animation":
                add(result, NEXONIC + "media/animation.m3u", "Nexonic · Animación general", "media");
                add(result, IPTV_ORG_ES + "categories/animation.m3u", "IPTV-org · Animación", "live");
                break;

            case "music":
                add(result, NEXONIC + "categories/music.m3u", "Nexonic · Música", "live");
                add(result, IPTV_ORG_ES + "categories/music.m3u", "IPTV-org · Música en español", "live");
                break;

            case "radio":
                add(result, NEXONIC + "radio/countries/pe.m3u", "Nexonic · Radios del Perú", "radio");
                add(result, NEXONIC + "radio/all.m3u", "Nexonic · Radios del mundo", "radio");
                break;

            case "quality":
                add(result, NEXONIC + "quality/4k.m3u", "Nexonic · Emisiones 4K", "live");
                add(result, NEXONIC + "quality/1080p.m3u", "Nexonic · Emisiones 1080p", "live");
                add(result, NEXONIC + "quality/720p.m3u", "Nexonic · Emisiones 720p", "live");
                break;

            case "openmedia":
                add(result, NEXONIC + "media/all.m3u", "Nexonic · Cine y video de acceso abierto", "media");
                break;

            case "kids":
                add(result, NEXONIC + "categories/kids.m3u", "Nexonic · Infantil", "live");
                add(result, IPTV_ORG_ES + "categories/kids.m3u", "IPTV-org · Infantil en español", "live");
                add(result, IPTV_ORG_ES + "categories/family.m3u", "IPTV-org · Familiar en español", "live");
                add(result, IPTV_ORG_ES + "categories/education.m3u", "IPTV-org · Educación en español", "live");
                break;

            default:
                break;
        }
        return Collections.unmodifiableList(result);
    }

    private static void country(List<Source> sources, String code, String name) {
        add(sources, NEXONIC + "countries/" + code + ".m3u", "Nexonic · " + name, "live");
    }

    private static void add(List<Source> sources, String url, String label, String kind) {
        sources.add(new Source(url, label, kind));
    }
}
