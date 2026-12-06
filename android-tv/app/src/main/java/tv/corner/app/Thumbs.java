package tv.corner.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import okhttp3.Request;
import okhttp3.Response;

public final class Thumbs {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final Map<String, Bitmap> CACHE = Collections.synchronizedMap(new LinkedHashMap<String, Bitmap>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
            return size() > 80;
        }
    });

    private Thumbs() {}

    public static void load(final ImageView view, final String url) {
        view.setImageDrawable(null);
        view.setTag(url);
        if (url == null || url.length() == 0 || !url.startsWith("http")) return;
        Bitmap cached = CACHE.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bitmap = fetch(url);
                if (bitmap == null) return;
                CACHE.put(url, bitmap);
                view.post(new Runnable() {
                    @Override
                    public void run() {
                        if (url.equals(view.getTag())) view.setImageBitmap(bitmap);
                    }
                });
            }
        });
    }

    private static Bitmap fetch(String url) {
        Response response = null;
        try {
            Request request = new Request.Builder().url(url).header("User-Agent", Net.AGENTS[0]).build();
            response = Net.client().newCall(request).execute();
            if (!response.isSuccessful() || response.body() == null) return null;
            InputStream in = response.body().byteStream();
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = in.read(buf)) >= 0) {
                total += n;
                if (total > 1_500_000) return null;
                raw.write(buf, 0, n);
            }
            byte[] data = raw.toByteArray();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            int sample = 1;
            while (bounds.outWidth / sample > 180 || bounds.outHeight / sample > 260) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Exception error) {
            return null;
        } finally {
            if (response != null) response.close();
        }
    }
}
