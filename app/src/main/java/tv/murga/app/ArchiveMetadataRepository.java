package tv.murga.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import org.json.JSONObject;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArchiveMetadataRepository {
    public interface Callback { void done(Metadata metadata); }
    public static class Metadata {
        public String title = "";
        public String description = "";
        public String creator = "";
        public String date = "";
        public String licenseUrl = "";
        public String subjects = "";
    }

    private static final long TTL_MS = 30L * 24L * 60L * 60L * 1000L;
    private final SharedPreferences preferences;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public ArchiveMetadataRepository(Context context) {
        preferences = context.getSharedPreferences("murga_archive_metadata", Context.MODE_PRIVATE);
    }

    public void fetch(Channel channel, Callback callback) {
        String identifier = identifierFromSource(channel == null ? null : channel.sourceUrl);
        if (identifier.isEmpty()) {
            main.post(() -> callback.done(null));
            return;
        }

        String key = "item_" + identifier;
        String cached = preferences.getString(key, null);
        long savedAt = preferences.getLong(key + "_time", 0L);
        if (cached != null) {
            Metadata value = parseCache(cached);
            main.post(() -> callback.done(value));
            if (System.currentTimeMillis() - savedAt < TTL_MS) return;
        }

        executor.execute(() -> {
            Metadata value = null;
            try {
                JSONObject response = download(identifier);
                JSONObject metadata = response.optJSONObject("metadata");
                if (metadata != null) {
                    value = parse(metadata);
                    preferences.edit()
                            .putString(key, valueToJson(value).toString())
                            .putLong(key + "_time", System.currentTimeMillis())
                            .apply();
                }
            } catch (Exception ignored) {}
            Metadata result = value;
            if (result != null || cached == null) main.post(() -> callback.done(result));
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    static String identifierFromSource(String source) {
        if (source == null || source.trim().isEmpty()) return "";
        try {
            URI uri = new URI(source.trim());
            String host = uri.getHost();
            if (host == null || !(host.equalsIgnoreCase("archive.org") ||
                    host.equalsIgnoreCase("www.archive.org"))) return "";
            String[] parts = uri.getPath().split("/");
            for (int i = 0; i < parts.length - 1; i++) {
                if ("details".equals(parts[i]) || "download".equals(parts[i])) {
                    String id = URLDecoder.decode(parts[i + 1], "UTF-8");
                    return id.matches("[A-Za-z0-9._-]{1,150}") ? id : "";
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private JSONObject download(String identifier) throws Exception {
        HttpURLConnection connection = (HttpURLConnection)
                new URL("https://archive.org/metadata/" + identifier).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "MURGA-TV/1.0.2 (Android TV)");
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IllegalStateException("HTTP " + status);
            try (BufferedInputStream in = new BufferedInputStream(connection.getInputStream());
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int n;
                int total = 0;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > 2 * 1024 * 1024) throw new IllegalStateException("Metadata response too large");
                    out.write(buffer, 0, n);
                }
                return new JSONObject(out.toString("UTF-8"));
            }
        } finally {
            connection.disconnect();
        }
    }

    private Metadata parse(JSONObject json) {
        Metadata m = new Metadata();
        m.title = value(json, "title");
        m.description = clean(value(json, "description"));
        m.creator = clean(value(json, "creator"));
        m.date = first(value(json, "date"), value(json, "year"));
        m.licenseUrl = first(value(json, "licenseurl"), value(json, "rights"));
        m.subjects = clean(value(json, "subject"));
        return m;
    }

    private Metadata parseCache(String json) {
        try { return parse(new JSONObject(json)); }
        catch (Exception ignored) { return null; }
    }

    private JSONObject valueToJson(Metadata m) {
        JSONObject json = new JSONObject();
        try {
            json.put("title", m.title);
            json.put("description", m.description);
            json.put("creator", m.creator);
            json.put("date", m.date);
            json.put("licenseurl", m.licenseUrl);
            json.put("subject", m.subjects);
        } catch (Exception ignored) {}
        return json;
    }

    private String value(JSONObject json, String key) {
        Object raw = json.opt(key);
        if (raw == null || raw == JSONObject.NULL) return "";
        if (raw instanceof org.json.JSONArray) {
            org.json.JSONArray a = (org.json.JSONArray) raw;
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < a.length(); i++) {
                String item = a.optString(i, "");
                if (!item.isEmpty()) {
                    if (out.length() > 0) out.append(", ");
                    out.append(item);
                }
            }
            return out.toString();
        }
        return String.valueOf(raw);
    }

    private String clean(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String text = Html.fromHtml(raw).toString().replace('\u00a0', ' ').trim();
        text = text.replaceAll("[\\t ]+", " ").replaceAll("\\n{3,}", "\\n\\n");
        return text.length() > 2400 ? text.substring(0, 2397) + "…" : text;
    }

    private String first(String... values) {
        for (String value : values) if (value != null && !value.trim().isEmpty()) return value.trim();
        return "";
    }
}
