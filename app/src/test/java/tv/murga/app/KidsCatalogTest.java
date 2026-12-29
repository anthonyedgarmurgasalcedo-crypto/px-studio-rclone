package tv.murga.app;

import org.junit.Test;
import static org.junit.Assert.*;

import java.util.List;

public class KidsCatalogTest {
    @Test public void containsOfficialPreschoolPublishersAndNoUnofficialStreamUrls() {
        List<Channel> items = KidsCatalog.build();
        assertEquals(5, items.size());
        assertTrue(items.stream().anyMatch(c -> c.name.contains("Plim Plim")));
        assertTrue(items.stream().anyMatch(c -> c.name.contains("Aprende Peque")));
        assertTrue(items.stream().anyMatch(c -> c.name.contains("Roma")));
        assertTrue(items.stream().anyMatch(c -> c.name.contains("Blippi")));
        for (Channel item : items) {
            assertEquals("kids_external", item.kind);
            assertTrue(item.url.startsWith("https://"));
            assertTrue(item.sourceUrl.startsWith("https://"));
            assertEquals("Enlace oficial", item.source);
            assertFalse("No debemos etiquetar los accesos externos como libres de anuncios",
                    item.plot.toLowerCase().contains("sin anuncios"));
        }
    }
}
