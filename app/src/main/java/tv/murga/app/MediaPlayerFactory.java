package tv.murga.app;

import android.content.Context;

import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import java.util.HashMap;
import java.util.Map;

/** Single source of truth for the production Media3 playback pipeline. */
public final class MediaPlayerFactory {
    private MediaPlayerFactory() {}

    public static ExoPlayer create(Context context, Map<String, String> headers) {
        HashMap<String, String> requestHeaders = new HashMap<>();
        requestHeaders.put("User-Agent", "MURGA-TV/1.0.4 (Android TV)");
        if (headers != null) requestHeaders.putAll(headers);
        String userAgent = requestHeaders.get("User-Agent");
        if (userAgent == null || userAgent.trim().isEmpty()) userAgent = "MURGA-TV/1.0.4 (Android TV)";
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(userAgent)
                .setDefaultRequestProperties(requestHeaders)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(25000);
        return new ExoPlayer.Builder(context).setMediaSourceFactory(
                new DefaultMediaSourceFactory(context).setDataSourceFactory(http)).build();
    }
}
