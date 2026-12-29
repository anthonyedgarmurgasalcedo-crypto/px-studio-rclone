package tv.murga.app;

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
        String[] lines = input.replace("\uFEFF", "").split("\\r?\\n");
        Map<String, String> attrs = new HashMap<>();
        String title = "";
        String group = "";
        Set<String> seen = new HashSet<>();

        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF:")) {
                attrs.clear();
                int comma = line.indexOf(',');
                String header = comma >= 0 ? line.substring(0, comma) : line;
                title = comma >= 0 ? line.substring(comma + 1).trim() : "Sin título";
                Matcher m = ATTR.matcher(header);
                while (m.find()) attrs.put(m.group(1).toLowerCase(Locale.ROOT), m.group(2));
                group = first(attrs.get("group-title"), attrs.get("group"), "");
                continue;
            }
            if (line.startsWith("#EXTGRP:")) {
                group = line.substring(9).trim();
                continue;
            }
            if (line.startsWith("#")) continue;
            if (title.isEmpty()) continue;

            String kind = first(attrs.get("x-type"), attrs.get("kind"), expectedKind, "live").toLowerCase(Locale.ROOT);
            if ("live".equals(expectedKind) && (kind.contains("movie") || kind.contains("series") || kind.equals("vod"))) {
                title = "";
                continue;
            }
            if ("movies".equals(expectedKind)) kind = "movie";
            if ("series".equals(expectedKind)) kind = "series";

            if (seen.add(line)) {
                Channel c = new Channel();
                c.name = title;
                c.url = line;
                c.logo = attrs.get("tvg-logo");
                c.group = group;
                c.tvgId = attrs.get("tvg-id");
                c.country = first(attrs.get("tvg-country"), attrs.get("country"), "");
                c.language = first(attrs.get("tvg-language"), attrs.get("language"), "");
                c.kind = kind;
                c.source = source;
                c.year = first(attrs.get("x-year"), attrs.get("year"), "");
                c.rating = first(attrs.get("x-rating"), attrs.get("rating"), "");
                c.plot = first(attrs.get("x-plot"), attrs.get("plot"), attrs.get("description"), "");
                c.license = first(attrs.get("x-licence"), attrs.get("x-license"), attrs.get("licence"), attrs.get("license"), "Sin declarar");
                c.tier = first(attrs.get("x-tier"), attrs.get("tier"), "");
                result.add(c);
            }
            title = "";
            attrs.clear();
        }
        return result;
    }

    private static String first(String... values) {
        for (String value : values) if (value != null && !value.trim().isEmpty()) return value.trim();
        return "";
    }
}