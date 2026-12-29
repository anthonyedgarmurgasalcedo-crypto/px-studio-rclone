package tv.murga.app;

import java.util.LinkedHashMap;
import java.util.Map;

public class Channel {
    public String name = "";
    public String url = "";
    public String logo = "";
    public String group = "";
    public String tvgId = "";
    public String country = "";
    public String language = "";
    public String kind = "";
    public String source = "";
    public String sourceUrl = "";
    public String year = "";
    public String rating = "";
    public String plot = "";
    public String license = "";
    public String tier = "";
    public final Map<String, String> headers = new LinkedHashMap<>();

    public boolean isVod() {
        String k = kind == null ? "" : kind.toLowerCase();
        return k.contains("movie") || k.contains("series") || k.contains("vod");
    }
}
