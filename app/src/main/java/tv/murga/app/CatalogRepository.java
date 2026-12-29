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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class CatalogRepository {
    public interface Callback { void done(List<Channel> channels, int failedSources); }

    private static final long REFRESH_TTL_MS = 6L * 60L * 60L * 1000L;
    private static final int MAX_PLAYLIST_BYTES = 30 * 1024 * 1024;

    private final File cacheDir;
    private final SharedPreferences preferences;
    private final ExecutorService refreshExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService downloadExecutor = Executors.newFixedThreadPool(4);

    public CatalogRepository(Context context) {
        cacheDir = new File(context.getFilesDir(), "murga-catalogs");
        if (!cacheDir.exists() && !cacheDir.mkdirs()) {
            throw new IllegalStateException("No se pudo crear el caché de catálogos");
        }
        preferences = context.getSharedPreferences("murga_catalog_cache", Context.MODE_PRIVATE);
    }

    public List<Channel> cached(String section) {
        return collect(section);
    }

    /** Refreshes independent feeds in parallel while preserving each last-known-good cache. */
    public void refresh(String section, boolean force, Callback callback) {
        refreshExecutor.execute(() -> {
            List<PlaylistSourceCatalog.Source> sources = PlaylistSourceCatalog.sources(section);
            if (sources.isEmpty()) {
                if (callback != null) callback.done(new ArrayList<>(), 0);
                return;
            }

            AtomicInteger failed = new AtomicInteger(0);
            CountDownLatch completed = new CountDownLatch(sources.size());
            for (PlaylistSourceCatalog.Source source : sources) {
                downloadExecutor.execute(() -> {
                    try {
                        File cache = cacheFile(source.url);
                        String stampKey = "fetched_" + sha256(source.url);
                        long lastFetch = preferences.getLong(stampKey, 0L);
                        boolean stale = System.currentTimeMillis() - lastFetch >= REFRESH_TTL_MS;
                        if (!force && cache.exists() && !stale) return;

                        String body = download(source.url);
                        if (body == null || !body.contains("#EXTINF:")) {
                            throw new IllegalStateException("La respuesta no contiene elementos M3U");
                        }
                        write(cache, body);
                        preferences.edit().putLong(stampKey, System.currentTimeMillis()).apply();
                    } catch (Exception e) {
                        failed.incrementAndGet();
                    } finally {
                        completed.countDown();
                    }
                });
            }

            try {
                if (!completed.await(90, TimeUnit.SECONDS)) {
                    failed.addAndGet((int) completed.getCount());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                failed.addAndGet((int) completed.getCount());
            }

            if (callback != null) callback.done(collect(section), failed.get());
        });
    }

    public void shutdown() {
        refreshExecutor.shutdownNow();
        downloadExecutor.shutdownNow();
    }

    private List<Channel> collect(String section) {
        LinkedHashMap<String, Channel> unique = new LinkedHashMap<>();
        for (PlaylistSourceCatalog.Source source : PlaylistSourceCatalog.sources(section)) {
            File file = cacheFile(source.url);
            if (!file.exists()) continue;
            try {
                String body = read(file);
                for (Channel channel : M3uParser.parse(body, source.label, source.kind)) {
                    if (channel.url == null || channel.url.trim().isEmpty()) continue;
                    unique.putIfAbsent(channel.url.trim(), channel);
                }
            } catch (Exception ignored) {
                // A corrupt cache file is skipped; other sources remain usable.
            }
        }
        return new ArrayList<>(unique.values());
    }

    private String download(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(18000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "MURGA-TV/1.1.0 (Android TV)");
        connection.setRequestProperty("Accept", "application/vnd.apple.mpegurl, audio/x-mpegurl, text/plain, */*");
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
            try (BufferedInputStream in = new BufferedInputStream(connection.getInputStream());
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[32768];
                int count;
                int total = 0;
                while ((count = in.read(buffer)) != -1) {
                    total += count;
                    if (total > MAX_PLAYLIST_BYTES) {
                        throw new IllegalStateException("La lista superó el límite de " + MAX_PLAYLIST_BYTES + " bytes");
                    }
                    out.write(buffer, 0, count);
                }
                String body = out.toString("UTF-8");
                if (body.startsWith("<!DOCTYPE") || body.startsWith("<html") || body.contains("404: Not Found")) {
                    throw new IllegalStateException("El servidor devolvió HTML en lugar de M3U");
                }
                return body;
            }
        } finally {
            connection.disconnect();
        }
    }

    private File cacheFile(String address) {
        return new File(cacheDir, sha256(address) + ".m3u");
    }

    private void write(File file, String content) throws Exception {
        File temporary = new File(file.getAbsolutePath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(content.getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
        }
        if (!temporary.renameTo(file)) {
            try (FileInputStream in = new FileInputStream(temporary);
                 FileOutputStream out = new FileOutputStream(file)) {
                byte[] buffer = new byte[32768];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                out.flush();
                out.getFD().sync();
            }
            if (!temporary.delete()) temporary.deleteOnExit();
        }
    }

    private String read(File file) throws Exception {
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toString("UTF-8");
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));
            StringBuilder builder = new StringBuilder();
            for (byte b : digest) builder.append(String.format("%02x", b));
            return builder.toString();
        } catch (Exception e) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
