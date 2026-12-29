package tv.murga.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Central catalogue of public playlists. Each source is fetched and cached independently. */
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
                country(result, "ec", "Ecuador");
                country(result, "mx", "México");
                country(result, "pe", "Perú");
                country(result, "uy", "Uruguay");
                country(result, "ve", "Venezuela");
                break;
            case "peru":
                country(result, "pe", "Perú");
                add(result, IPTV_ORG + "countries/pe.m3u", "IPTV-org · Perú", "live");
                break;
            case "news":
                add(result, NEXONIC + "categories/news.m3u", "Nexonic · Noticias", "live");
                add(result, IPTV_ORG_ES + "categories/news.m3u", "IPTV-org · Noticias en español", "live");
                break;
            case "sports":
                add(result, NEXONIC + "categories/sports.m3u", "Nexonic · Deportes", "live");
                add(result, IPTV_ORG_ES + "categories/sports.m3u", "IPTV-org · Deportes en español", "live");
                break;
            case "movies":
                add(result, NEXONIC + "vod/movies.m3u", "Nexonic · Películas abiertas", "movies");
                break;
            case "series":
                add(result, NEXONIC + "vod/series.m3u", "Nexonic · Series abiertas", "series");
                break;
            case "documentary":
                add(result, NEXONIC + "categories/documentary.m3u", "Nexonic · Documentales", "live");
                add(result, IPTV_ORG_ES + "categories/documentary.m3u", "IPTV-org · Documentales en español", "live");
                add(result, NEXONIC + "categories/science.m3u", "Nexonic · Ciencia", "live");
                break;
            case "music":
                add(result, NEXONIC + "categories/music.m3u", "Nexonic · Música", "live");
                add(result, IPTV_ORG_ES + "categories/music.m3u", "IPTV-org · Música en español", "live");
                break;
            case "kids":
                add(result, NEXONIC + "categories/kids.m3u", "Nexonic · Infantil", "live");
                add(result, IPTV_ORG_ES + "categories/kids.m3u", "IPTV-org · Infantil en español", "live");
                add(result, IPTV_ORG_ES + "categories/family.m3u", "IPTV-org · Familiar en español", "live");
                add(result, IPTV_ORG_ES + "categories/education.m3u", "IPTV-org · Educación en español", "live");
                add(result, IPTV_ORG_ES + "categories/animation.m3u", "IPTV-org · Animación en español", "live");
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
