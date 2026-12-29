package tv.murga.app;

import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class M3uParser {
    private static final Pattern ATTR = Pattern.compile("([\\w-]+)=\"([^\"]*)\"");
    private M3uParser() {}

    public static ArrayList<Channel> parse(String input, String source, String expectedKind) {
        ArrayList<Channel> result = new ArrayList<>();
        if (input == null || input.isEmpty()) return result;
        String[] lines = input.replace(String.valueOf((char) 0xFEFF), "").split("\\r?\\n");
        Map<String, String> attrs = new HashMap<>();
        Map<String, String> headers = new HashMap<>();
        String title = "";
        String group = "";
        Set<String> seen = new HashSet<>();

        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF:")) {
                attrs.clear();
                headers.clear();
                int comma = findUnquotedComma(line);
                String header = comma >= 0 ? line.substring(0, comma) : line;
                title = comma >= 0 ? line.substring(comma + 1).trim() : "";
                Matcher m = ATTR.matcher(header);
                while (m.find()) attrs.put(m.group(1).toLowerCase(Locale.ROOT), unescape(m.group(2)));
                if (title.isEmpty()) title = first(attrs.get("tvg-name"), attrs.get("tvg-id"), "Sin título");
                group = first(attrs.get("group-title"), attrs.get("group"), "");
                continue;
            }
            if (line.startsWith("#EXTGRP:")) {
                group = line.substring(9).trim();
                continue;
            }
            if (line.startsWith("#EXTVLCOPT:")) {
                parseOption(line.substring(11), headers);
                continue;
            }
            if (line.startsWith("#EXTHTTP:")) {
                parseExtHttp(line.substring(9), headers);
                continue;
            }
            if (line.startsWith("#")) continue;
            if (title.isEmpty()) continue;

            String mediaUrl = line;
            int pipe = line.indexOf('|');
            if (pipe > 0) {
                mediaUrl = line.substring(0, pipe).trim();
                parseHeaderSuffix(line.substring(pipe + 1), headers);
            }
            if (mediaUrl.isEmpty()) {
                title = "";
                attrs.clear();
                headers.clear();
                continue;
            }

            String kind = first(attrs.get("x-type"), attrs.get("kind"), expectedKind, "live").toLowerCase(Locale.ROOT);
            if ("live".equals(expectedKind) && (kind.contains("movie") || kind.contains("series") || kind.equals("vod"))) {
                title = "";
                attrs.clear();
                headers.clear();
                continue;
            }
            if ("movies".equals(expectedKind)) kind = "movie";
            if ("series".equals(expectedKind)) kind = "series";

            if (seen.add(mediaUrl)) {
                Channel c = new Channel();
                c.name = title;
                c.url = mediaUrl;
                c.logo = attrs.get("tvg-logo");
                c.group = group;
                c.tvgId = attrs.get("tvg-id");
                c.country = first(attrs.get("tvg-country"), attrs.get("country"), "");
                c.language = first(attrs.get("tvg-language"), attrs.get("language"), "");
                c.kind = kind;
                c.source = source;
                c.sourceUrl = first(attrs.get("x-source"), attrs.get("source"), "");
                c.year = first(attrs.get("x-year"), attrs.get("year"), "");
                c.rating = first(attrs.get("x-rating"), attrs.get("rating"), "");
                c.plot = first(attrs.get("x-plot"), attrs.get("plot"), attrs.get("description"), "");
                c.license = first(attrs.get("x-licence"), attrs.get("x-license"), attrs.get("licence"), attrs.get("license"), "Sin declarar");
                c.tier = first(attrs.get("x-tier"), attrs.get("tier"), "");
                c.headers.putAll(headers);
                result.add(c);
            }
            title = "";
            attrs.clear();
            headers.clear();
        }
        return result;
    }

    private static int findUnquotedComma(String line) {
        boolean quoted = false;
        boolean escaped = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (escaped) { escaped = false; continue; }
            if (c == '\\' && quoted) { escaped = true; continue; }
            if (c == '"') { quoted = !quoted; continue; }
            if (c == ',' && !quoted) return i;
        }
        return -1;
    }

    private static String unescape(String value) {
        return value == null ? "" : value.replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static void parseOption(String option, Map<String, String> headers) {
        int equals = option.indexOf('=');
        if (equals <= 0) return;
        String key = option.substring(0, equals).trim().toLowerCase(Locale.ROOT);
        String value = option.substring(equals + 1).trim();
        if ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'"))) {
            value = value.substring(1, value.length() - 1);
        }
        if (key.equals("http-user-agent")) headers.put("User-Agent", value);
        else if (key.equals("http-referrer") || key.equals("http-referer")) headers.put("Referer", value);
        else if (key.equals("http-origin")) headers.put("Origin", value);
        else if (key.equals("http-cookie")) headers.put("Cookie", value);
        else if (key.startsWith("http-")) headers.put(key.substring(5), value);
    }

    private static void parseHeaderSuffix(String suffix, Map<String, String> headers) {
        for (String part : suffix.split("&")) {
            int equals = part.indexOf('=');
            if (equals <= 0) continue;
            try {
                String key = URLDecoder.decode(part.substring(0, equals), "UTF-8");
                String value = URLDecoder.decode(part.substring(equals + 1), "UTF-8");
                if (key.equalsIgnoreCase("user-agent")) key = "User-Agent";
                else if (key.equalsIgnoreCase("referer") || key.equalsIgnoreCase("referrer")) key = "Referer";
                else if (key.equalsIgnoreCase("origin")) key = "Origin";
                else if (key.equalsIgnoreCase("cookie")) key = "Cookie";
                headers.put(key, value);
            } catch (Exception ignored) {}
        }
    }

    private static void parseExtHttp(String raw, Map<String, String> headers) {
        try {
            org.json.JSONObject json = new org.json.JSONObject(raw);
            java.util.Iterator<String> keys = json.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                headers.put(key, json.optString(key));
            }
        } catch (Exception ignored) {}
    }

    private static String first(String... values) {
        for (String value : values) if (value != null && !value.trim().isEmpty()) return value.trim();
        return "";
    }
}
