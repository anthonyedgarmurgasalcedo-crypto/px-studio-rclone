package tv.murga.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class M3uParserTest {
    @Test public void parsesChannelAndMetadata() {
        String m3u = "#EXTM3U\n#EXTINF:-1 tvg-id=\"pe.news\" group-title=\"Noticias\" x-year=\"2024\" x-licence=\"CC0\",Canal Perú\nhttps://example.com/live.m3u8\n";
        Channel c = M3uParser.parse(m3u, "Prueba", "live").get(0);
        assertEquals("Canal Perú", c.name);
        assertEquals("Noticias", c.group);
        assertEquals("2024", c.year);
        assertEquals("CC0", c.license);
        assertEquals("https://example.com/live.m3u8", c.url);
    }

    @Test public void moviesOverrideKindAndKeepXMetadata() {
        String m3u = "#EXTM3U\n#EXTINF:-1 x-year=\"1999\" x-rating=\"8.2\" x-plot=\"Una historia, con una coma.\" x-licence=\"Public Domain\" x-source=\"https://archive.org/details/sample-film\",Película abierta\nhttps://example.com/movie.mp4\n";
        Channel c = M3uParser.parse(m3u, "Catálogo", "movies").get(0);
        assertEquals("movie", c.kind);
        assertEquals("1999", c.year);
        assertEquals("8.2", c.rating);
        assertEquals("Una historia, con una coma.", c.plot);
        assertEquals("https://archive.org/details/sample-film", c.sourceUrl);
        assertTrue(c.isVod());
    }

    @Test public void skipsVODWhenParsingLivePlaylist() {
        String m3u = "#EXTM3U\n#EXTINF:-1 x-type=\"movie\",No es canal\nhttps://example.com/movie.mp4\n#EXTINF:-1,Canal real\nhttps://example.com/live.m3u8\n";
        assertEquals(1, M3uParser.parse(m3u, "Prueba", "live").size());
    }

    @Test public void readsVlcOptionsAndUrlSuffixHeaders() {
        String m3u = "#EXTM3U\n#EXTINF:-1,Canal con cabeceras\n#EXTVLCOPT:http-user-agent=TestAgent\n#EXTVLCOPT:http-referrer=https://ref.example/\nhttps://stream.example/live.m3u8|Cookie=a%3Db%3Bc%3Dd\n";
        Channel c = M3uParser.parse(m3u, "Prueba", "live").get(0);
        assertEquals("https://stream.example/live.m3u8", c.url);
        assertEquals("TestAgent", c.headers.get("User-Agent"));
        assertEquals("https://ref.example/", c.headers.get("Referer"));
        assertEquals("a=b;c=d", c.headers.get("Cookie"));
    }

    @Test public void fallbackTitleUsesTvgName() {
        String m3u = "#EXTM3U\n#EXTINF:-1 tvg-name=\"Canal de prueba\"\nhttps://example.com/live.m3u8\n";
        Channel c = M3uParser.parse(m3u, "Prueba", "live").get(0);
        assertEquals("Canal de prueba", c.name);
    }

    @Test public void archiveSourceIdentifierIsRestrictedToArchiveOrg() {
        assertEquals("sample-film", ArchiveMetadataRepository.identifierFromSource("https://archive.org/details/sample-film"));
        assertEquals("", ArchiveMetadataRepository.identifierFromSource("https://example.org/details/sample-film"));
    }
    @Test public void preservesCountryLanguageAndSourceMetadataForFilters() {
        String m3u = "#EXTM3U\n#EXTINF:-1 tvg-country=\"PE\" tvg-language=\"Spanish\" group-title=\"Noticias\",Canal de Perú\nhttps://example.com/pe.m3u8\n";
        Channel c = M3uParser.parse(m3u, "Nexonic · Perú", "live").get(0);
        assertEquals("PE", c.country);
        assertEquals("Spanish", c.language);
        assertEquals("Noticias", c.group);
        assertEquals("Nexonic · Perú", c.source);
    }

    @Test public void parsesPeruvianRadioFeedAsRadioNotVod() {
        String m3u = "#EXTM3U\\n#EXTINF:-1 tvg-country=\\\"PE\\\" group-title=\\\"Radio · Peru\\\",Radio de prueba\\nhttps://radio.example/stream.aac\\n";
        Channel channel = M3uParser.parse(m3u, "Nexonic · Radios del Perú", "radio").get(0);
        assertEquals("radio", channel.kind);
        assertEquals("PE", channel.country);
        assertFalse(channel.isVod());
    }

    @Test public void keepsOpenMediaDistinctFromSeriesAndMovies() {
        String m3u = "#EXTM3U\\n#EXTINF:-1 x-licence=\\\"CC0\\\",Video abierto\\nhttps://media.example/video.mp4\\n";
        Channel channel = M3uParser.parse(m3u, "Medios abiertos", "media").get(0);
        assertEquals("media", channel.kind);
        assertEquals("CC0", channel.license);
        assertFalse(channel.isVod());
    }

}
