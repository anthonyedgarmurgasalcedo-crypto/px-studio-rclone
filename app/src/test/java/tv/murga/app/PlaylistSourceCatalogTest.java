package tv.murga.app;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class PlaylistSourceCatalogTest {
    @Test public void containsExpandedViewerSections() {
        assertTrue(PlaylistSourceCatalog.sources("live").size() >= 4);
        assertTrue(PlaylistSourceCatalog.sources("latam").size() >= 20);
        assertTrue(PlaylistSourceCatalog.sources("peru").size() >= 3);
        assertTrue(PlaylistSourceCatalog.sources("news").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("sports").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("entertainment").size() >= 8);
        assertTrue(PlaylistSourceCatalog.sources("education").size() >= 4);
        assertTrue(PlaylistSourceCatalog.sources("documentary").size() >= 3);
        assertTrue(PlaylistSourceCatalog.sources("animation").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("music").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("radio").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("quality").size() >= 3);
        assertTrue(PlaylistSourceCatalog.sources("openmedia").size() >= 1);
        assertTrue(PlaylistSourceCatalog.sources("kids").size() >= 4);
    }

    @Test public void allPlaylistFeedsUseHttpsAndAreUniqueWithinTheirSection() {
        String[] sections = {"live", "latam", "peru", "news", "sports", "entertainment",
                "education", "movies", "series", "documentary", "animation", "music",
                "radio", "quality", "openmedia", "kids"};
        for (String section : sections) {
            List<PlaylistSourceCatalog.Source> sources = PlaylistSourceCatalog.sources(section);
            Set<String> urls = new HashSet<>();
            for (PlaylistSourceCatalog.Source source : sources) {
                assertTrue(section + " source must use HTTPS: " + source.url,
                        source.url.startsWith("https://"));
                assertFalse(section + " contains a duplicate feed: " + source.url,
                        urls.contains(source.url));
                urls.add(source.url);
                assertNotNull(source.label);
                assertFalse(source.label.trim().isEmpty());
                assertNotNull(source.kind);
                assertFalse(source.kind.trim().isEmpty());
            }
        }
    }

    @Test public void kidsSectionUsesSeparateChildAndFamilyCategories() {
        List<PlaylistSourceCatalog.Source> sources = PlaylistSourceCatalog.sources("kids");
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/categories/kids.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/categories/family.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/categories/education.m3u")));
        assertFalse(sources.stream().anyMatch(s -> s.url.contains("/media/animation.m3u")));
    }

    @Test public void latinAmericaIncludesSeveralCountryFeedsAndSpanishLanguage() {
        List<PlaylistSourceCatalog.Source> sources = PlaylistSourceCatalog.sources("latam");
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/languages/es.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/languages/spa.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/regions/southam.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/countries/ar.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/countries/mx.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/countries/pe.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/countries/br.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/countries/ve.m3u")));
    }

    @Test public void radioAndQualityFeedsAreSeparatedFromLiveTv() {
        for (PlaylistSourceCatalog.Source source : PlaylistSourceCatalog.sources("radio")) {
            assertEquals("radio", source.kind);
            assertTrue(source.url.contains("/radio/"));
        }
        List<PlaylistSourceCatalog.Source> quality = PlaylistSourceCatalog.sources("quality");
        assertTrue(quality.stream().anyMatch(s -> s.url.endsWith("/4k.m3u")));
        assertTrue(quality.stream().anyMatch(s -> s.url.endsWith("/1080p.m3u")));
        assertTrue(quality.stream().anyMatch(s -> s.url.endsWith("/720p.m3u")));
    }
}
