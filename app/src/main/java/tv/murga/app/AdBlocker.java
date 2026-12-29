package tv.murga.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Conservative host-level ad filtering for MURGA TV's native Media3 player only.
 *
 * The upstream AdGuard DNS filter is downloaded as data at runtime. Only simple,
 * whole-host rules (||host^) are extracted; cosmetic, path, regex, wildcard and
 * exception rules are intentionally ignored. This is not a system-wide VPN/DNS filter.
 */
public final class AdBlocker {
    private static final String PREFS = "murga_ad_filter";
    private static final String KEY_RULES = "host_rules";
    private static final String KEY_UPDATED = "updated_at";
    private static final String KEY_LAST_ATTEMPT = "last_attempt";
    private static final String FILTER_URL =
            "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt";
    private static final long REFRESH_TTL_MS = 24L * 60L * 60L * 1000L;
    private static final long RETRY_INTERVAL_MS = 6L * 60L * 60L * 1000L;
    private static final int MAX_FILTER_BYTES = 8 * 1024 * 1024;
    private static final int MAX_HOSTS = 100000;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean INITIALIZATION_QUEUED = new AtomicBoolean(false);
    private static final Set<String> PROTECTED_MEDIA_ROOTS = immutableProtectedMediaRoots();
    private static volatile Set<String> blockedHosts = immutableBuiltIns();

    private AdBlocker() {}

    private static Set<String> immutableProtectedMediaRoots() {
        HashSet<String> roots = new HashSet<>();
        Collections.addAll(roots,
                "googlevideo.com", "youtube.com", "youtu.be", "ytimg.com",
                "cloudfront.net", "amazonaws.com", "akamaized.net", "akamaihd.net",
                "fastly.net", "azureedge.net");
        return Collections.unmodifiableSet(roots);
    }

    private static Set<String> immutableBuiltIns() {
        HashSet<String> hosts = new HashSet<>();
        Collections.addAll(hosts,
                "doubleclick.net",
                "googlesyndication.com",
                "googleadservices.com",
                "adservice.google.com",
                "adnxs.com",
                "adsrvr.org",
                "adform.net",
                "taboola.com",
                "outbrain.com",
                "criteo.com",
                "rubiconproject.com",
                "pubmatic.com");
        return Collections.unmodifiableSet(hosts);
    }

    public static boolean isEnabled(Context context) {
        return context.getSharedPreferences("murga_settings", Context.MODE_PRIVATE)
                .getBoolean("ad_protection_enabled", true);
    }

    public static void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences("murga_settings", Context.MODE_PRIVATE)
                .edit().putBoolean("ad_protection_enabled", enabled).apply();
    }

    /** Loads the last downloaded domain rules and refreshes them without blocking the UI. */
    public static void initialize(Context context) {
        if (!INITIALIZATION_QUEUED.compareAndSet(false, true)) return;
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                String cached = prefs.getString(KEY_RULES, "");
                Set<String> cachedHosts = parseCachedHosts(cached);
                if (!cachedHosts.isEmpty()) {
                    blockedHosts = mergeWithBuiltIns(cachedHosts);
                }

                long now = System.currentTimeMillis();
                long updated = prefs.getLong(KEY_UPDATED, 0L);
                long lastAttempt = prefs.getLong(KEY_LAST_ATTEMPT, 0L);
                boolean stale = now - updated >= REFRESH_TTL_MS || cachedHosts.isEmpty();
                if (stale && now - lastAttempt >= RETRY_INTERVAL_MS) {
                    prefs.edit().putLong(KEY_LAST_ATTEMPT, now).apply();
                    downloadAndStore(prefs);
                }
            } finally {
                INITIALIZATION_QUEUED.set(false);
            }
        });
    }

    public static boolean shouldBlock(Uri uri) {
        return uri != null && shouldBlockHost(uri.getHost());
    }

    public static boolean shouldBlockHost(String host) {
        return isBlockedHost(host, blockedHosts);
    }

    static boolean isBlockedHost(String host, Set<String> rules) {
        if (host == null) return false;
        String normalized = host.trim().toLowerCase(Locale.ROOT);
        while (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (normalized.isEmpty() || matchesAnySuffix(normalized, PROTECTED_MEDIA_ROOTS)) return false;
        return matchesAnySuffix(normalized, rules);
    }

    /** Extracts only exact hostname rules; full EasyList-style syntax is not evaluated. */
    static Set<String> parseDomainRules(String filterText) {
        HashSet<String> result = new HashSet<>();
        if (filterText == null || filterText.isEmpty()) return result;

        String[] lines = filterText.split("\\r?\\n");
        for (String raw : lines) {
            if (result.size() >= MAX_HOSTS) break;
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")
                    || line.startsWith("@@") || !line.startsWith("||")) {
                continue;
            }

            String rule = line.substring(2);
            int end = rule.indexOf('^');
            if (end <= 0) continue;
            String options = rule.substring(end + 1);
            // Ignore request-type/party/path constraints rather than broadening their meaning.
            if (!options.isEmpty() && !"$important".equals(options)) continue;
            String host = rule.substring(0, end).toLowerCase(Locale.ROOT);
            if (isValidHostRule(host)) result.add(host);
        }
        return result;
    }

    /** Checks exact host and parent suffixes in O(number of labels), not O(number of rules). */
    private static boolean matchesAnySuffix(String host, Set<String> rules) {
        String candidate = host;
        while (!candidate.isEmpty()) {
            if (rules.contains(candidate)) return true;
            int dot = candidate.indexOf('.');
            if (dot < 0) break;
            candidate = candidate.substring(dot + 1);
        }
        return false;
    }

    private static boolean isValidHostRule(String host) {
        if (host.length() < 4 || host.length() > 253 || host.startsWith(".")
                || host.endsWith(".") || host.contains("..")) return false;
        if (host.indexOf('*') >= 0 || host.indexOf(':') >= 0 || host.indexOf('_') >= 0) return false;

        String[] labels = host.split("\\.");
        if (labels.length < 2) return false;
        boolean numericAddress = true;
        for (char ch : host.toCharArray()) {
            if (!(ch >= '0' && ch <= '9') && ch != '.') {
                numericAddress = false;
                break;
            }
        }
        if (numericAddress) return false;
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63 || label.startsWith("-") || label.endsWith("-")) {
                return false;
            }
            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);
                if (!(c >= 'a' && c <= 'z') && !(c >= '0' && c <= '9') && c != '-') {
                    return false;
                }
            }
        }
        return true;
    }

    private static Set<String> parseCachedHosts(String cached) {
        HashSet<String> hosts = new HashSet<>();
        if (cached == null || cached.isEmpty()) return hosts;
        for (String line : cached.split("\\n")) {
            String host = line.trim().toLowerCase(Locale.ROOT);
            if (isValidHostRule(host)) hosts.add(host);
            if (hosts.size() >= MAX_HOSTS) break;
        }
        return hosts;
    }

    private static Set<String> mergeWithBuiltIns(Set<String> dynamicHosts) {
        HashSet<String> merged = new HashSet<>(immutableBuiltIns());
        merged.addAll(dynamicHosts);
        return Collections.unmodifiableSet(merged);
    }

    private static void downloadAndStore(SharedPreferences prefs) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(FILTER_URL).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "MURGA-TV/1.2.0 Android-TV ad-filter");
            connection.setRequestProperty("Accept", "text/plain, */*");

            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) return;

            String text = readLimited(connection.getInputStream());
            Set<String> parsed = parseDomainRules(text);
            if (parsed.isEmpty()) return;

            StringBuilder serialized = new StringBuilder();
            for (String host : parsed) {
                if (serialized.length() > 0) serialized.append('\n');
                serialized.append(host);
            }
            prefs.edit()
                    .putString(KEY_RULES, serialized.toString())
                    .putLong(KEY_UPDATED, System.currentTimeMillis())
                    .apply();
            blockedHosts = mergeWithBuiltIns(parsed);
        } catch (Exception ignored) {
            // Keep the last known-good rules and the small built-in baseline.
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String readLimited(InputStream input) throws Exception {
        try (BufferedInputStream in = new BufferedInputStream(input);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[32768];
            int total = 0;
            int count;
            while ((count = in.read(buffer)) != -1) {
                total += count;
                if (total > MAX_FILTER_BYTES) {
                    throw new IllegalStateException("El filtro supera el tamaño permitido");
                }
                out.write(buffer, 0, count);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    public static String getFilterSource() {
        return FILTER_URL;
    }
}
