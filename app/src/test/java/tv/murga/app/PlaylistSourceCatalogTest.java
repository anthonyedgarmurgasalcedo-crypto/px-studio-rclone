package tv.murga.app;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class PlaylistSourceCatalogTest {
    @Test public void containsExpandedViewerSections() {
        assertTrue(PlaylistSourceCatalog.sources("live").size() >= 4);
        assertTrue(PlaylistSourceCatalog.sources("latam").size() >= 10);
        assertTrue(PlaylistSourceCatalog.sources("peru").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("news").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("sports").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("documentary").size() >= 3);
        assertTrue(PlaylistSourceCatalog.sources("music").size() >= 2);
        assertTrue(PlaylistSourceCatalog.sources("kids").size() >= 5);
    }

    @Test public void allPlaylistFeedsUseHttpsAndAreUniqueWithinTheirSection() {
        String[] sections = {"live", "latam", "peru", "news", "sports", "movies",
                "series", "documentary", "music", "kids"};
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
            }
        }
    }

    @Test public void kidsSectionUsesSeparateChildAndFamilyCategories() {
        List<PlaylistSourceCatalog.Source> sources = PlaylistSourceCatalog.sources("kids");
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/categories/kids.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/categories/family.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/categories/education.m3u")));
        assertTrue(sources.stream().anyMatch(s -> s.url.endsWith("/categories/animation.m3u")));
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
    }
}
