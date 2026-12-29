package tv.murga.app;

import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.*;

public class AdBlockerTest {
    @Test public void parsesOnlySimpleWholeHostBlockRules() {
        String filter = String.join("\n",
                "! comment",
                "[Adblock Plus 2.0]",
                "||ads.example.com^",
                "||sub.tracker.example.net^$important",
                "||conditional.example.org^$third-party",
                "@@||allowed.example.org^",
                "||path-only.example.com/banner.js",
                "||wild*.example.com^",
                "||singlelabel^",
                "||bad_domain.example^");

        Set<String> hosts = AdBlocker.parseDomainRules(filter);
        assertTrue(hosts.contains("ads.example.com"));
        assertTrue(hosts.contains("sub.tracker.example.net"));
        assertFalse(hosts.contains("conditional.example.org"));
        assertFalse(hosts.contains("allowed.example.org"));
        assertFalse(hosts.contains("path-only.example.com"));
        assertFalse(hosts.contains("singlelabel"));
        assertFalse(hosts.contains("bad_domain.example"));
        assertFalse(hosts.contains("1.2.3.4"));
        assertEquals(2, hosts.size());
    }

    @Test public void matchesExactHostAndSubdomainsButNotLookalikes() {
        Set<String> rules = Set.of("ads.example.com");

        assertTrue(AdBlocker.isBlockedHost("ads.example.com", rules));
        assertTrue(AdBlocker.isBlockedHost("video.ads.example.com", rules));
        assertTrue(AdBlocker.isBlockedHost("ADS.EXAMPLE.COM.", rules));
        assertFalse(AdBlocker.isBlockedHost("example.com", rules));
        assertFalse(AdBlocker.isBlockedHost("notads.example.com", rules));
        assertFalse(AdBlocker.isBlockedHost("ads.example.com.attacker.net", rules));
        assertFalse(AdBlocker.isBlockedHost(null, rules));
        assertFalse(AdBlocker.isBlockedHost("r1.googlevideo.com", Set.of("googlevideo.com")));
        assertFalse(AdBlocker.isBlockedHost("edge.cloudfront.net", Set.of("cloudfront.net")));
    }

    @Test public void builtinAdsHostsAreRecognizedWithoutBlockingCommonVideoHosts() {
        assertTrue(AdBlocker.shouldBlockHost("pagead2.googlesyndication.com"));
        assertTrue(AdBlocker.shouldBlockHost("ads.doubleclick.net"));
        assertFalse(AdBlocker.shouldBlockHost("cdn.example.tv"));
        assertFalse(AdBlocker.shouldBlockHost("googlevideo.com"));
        assertFalse(AdBlocker.shouldBlockHost("youtube.com"));
    }
}
