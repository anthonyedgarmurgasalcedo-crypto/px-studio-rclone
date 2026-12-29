package tv.murga.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ThumbnailLoader {
    private final LruCache<String, Bitmap> memoryCache;
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final Handler main = new Handler(Looper.getMainLooper());

    public ThumbnailLoader() {
        int cacheBytes = (int) Math.max(2L * 1024L * 1024L, Runtime.getRuntime().maxMemory() / 10L);
        memoryCache = new LruCache<String, Bitmap>(cacheBytes) {
            @Override protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    public void load(String address, ImageView target, boolean poster) {
        target.setScaleType(poster ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.CENTER_INSIDE);
        target.setImageResource(android.R.drawable.ic_menu_gallery);
        target.setTag(address);
        if (address == null || !(address.startsWith("https://") || address.startsWith("http://"))) return;
        Bitmap cached = memoryCache.get(address);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }
        executor.execute(() -> {
            Bitmap bitmap = download(address);
            if (bitmap == null) return;
            memoryCache.put(address, bitmap);
            main.post(() -> {
                Object tag = target.getTag();
                if (address.equals(tag)) target.setImageBitmap(bitmap);
            });
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private Bitmap download(String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(7000);
            connection.setReadTimeout(9000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "MURGA-TV/1.0.3 (Android TV)");
            try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int n, total = 0;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > 2 * 1024 * 1024) return null;
                    out.write(buffer, 0, n);
                }
                byte[] bytes = out.toByteArray();
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = Math.max(1, Math.min(4, Math.max(bounds.outWidth, bounds.outHeight) / 600));
                options.inPreferredConfig = Bitmap.Config.ARGB_8888;
                return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
