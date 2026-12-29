package tv.murga.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CatalogRepository {
    public interface Callback { void done(List<Channel> channels, int failedSources); }
    private static final long REFRESH_TTL_MS = 6L * 60L * 60L * 1000L;

    private static class Source {
        final String url, label, kind;
        Source(String u, String l, String k) { url=u; label=l; kind=k; }
    }

    private final File cacheDir;
    private final SharedPreferences preferences;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public CatalogRepository(Context context) {
        cacheDir = new File(context.getFilesDir(), "murga-catalogs");
        if (!cacheDir.exists()) cacheDir.mkdirs();
        preferences = context.getSharedPreferences("murga_catalog_cache", Context.MODE_PRIVATE);
    }

    public List<Channel> cached(String section) {
        return collect(section);
    }

    public void refresh(String section, boolean force, Callback callback) {
        executor.execute(() -> {
            int failed = 0;
            for (Source s : sources(section)) {
                File cache = cacheFile(s.url);
                String stampKey = "fetched_" + sha256(s.url);
                long lastFetch = preferences.getLong(stampKey, 0L);
                boolean stale = System.currentTimeMillis() - lastFetch >= REFRESH_TTL_MS;
                if (!force && cache.exists() && !stale) continue;
                try {
                    String body = download(s.url);
                    if (body != null && !body.trim().isEmpty()) {
                        write(cache, body);
                        preferences.edit().putLong(stampKey, System.currentTimeMillis()).apply();
                    } else failed++;
                } catch (Exception e) {
                    failed++;
                }
            }
            callback.done(collect(section), failed);
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private List<Channel> collect(String section) {
        LinkedHashMap<String, Channel> unique = new LinkedHashMap<>();
        for (Source s : sources(section)) {
            File f = cacheFile(s.url);
            if (!f.exists()) continue;
            try {
                String body = read(f);
                for (Channel c : M3uParser.parse(body, s.label, s.kind)) {
                    if (!c.url.isEmpty()) unique.putIfAbsent(c.url, c);
                }
            } catch (Exception ignored) {}
        }
        return new ArrayList<>(unique.values());
    }

    private List<Source> sources(String section) {
        ArrayList<Source> list = new ArrayList<>();
        switch (section) {
            case "peru":
                list.add(new Source("https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/pe.m3u", "Nexonic · Perú", "live"));
                list.add(new Source("https://iptv-org.github.io/iptv/countries/pe.m3u", "IPTV-org · Perú", "live"));
                break;
            case "movies":
                list.add(new Source("https://nexonic-technologies.github.io/nexonic-iptv/playlists/vod/movies.m3u", "Nexonic · Películas", "movies"));
                break;
            case "series":
                list.add(new Source("https://nexonic-technologies.github.io/nexonic-iptv/playlists/vod/series.m3u", "Nexonic · Series", "series"));
                break;
            default:
                list.add(new Source("https://nexonic-technologies.github.io/nexonic-iptv/playlists/all.m3u", "Nexonic · Global", "live"));
                list.add(new Source("https://iptv-org.github.io/iptv/index.m3u", "IPTV-org · Global", "live"));
                break;
        }
        return list;
    }

    private String download(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(25000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "MURGA-TV/1.0.1 (Android TV)");
        connection.setRequestProperty("Accept", "application/vnd.apple.mpegurl, audio/x-mpegurl, text/plain, */*");
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
            try (BufferedInputStream in = new BufferedInputStream(connection.getInputStream());
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[32768];
                int read;
                int total = 0;
                while ((read = in.read(buffer)) != -1) {
                    total += read;
                    if (total > 30 * 1024 * 1024) throw new IllegalStateException("Lista demasiado grande");
                    out.write(buffer, 0, read);
                }
                return out.toString("UTF-8");
            }
        } finally {
            connection.disconnect();
        }
    }

    private File cacheFile(String address) {
        return new File(cacheDir, sha256(address) + ".m3u");
    }

    private void write(File file, String content) throws Exception {
        File temp = new File(file.getAbsolutePath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(content.getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
        }
        if (!temp.renameTo(file)) {
            try (FileInputStream in = new FileInputStream(temp);
                 FileOutputStream out = new FileOutputStream(file)) {
                byte[] b = new byte[32768];
                int n;
                while ((n = in.read(b)) != -1) out.write(b, 0, n);
            }
            temp.delete();
        }
    }

    private String read(File file) throws Exception {
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[32768];
            int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            return out.toString("UTF-8");
        }
    }

    private String sha256(String s) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte value : digest) b.append(String.format("%02x", value));
            return b.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
