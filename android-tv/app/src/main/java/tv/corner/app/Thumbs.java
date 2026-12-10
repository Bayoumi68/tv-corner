package tv.corner.app;

import android.graphics.Bitmap;
import android.widget.ImageView;
import java.util.Collections;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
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

    private Thumbs() {
    }

    public static void load(final ImageView view, final String url) {
        view.setImageDrawable(null);
        view.setTag(url);
        if (url == null || url.length() == 0 || !url.startsWith("http")) {
            return;
        }
        Bitmap cached = CACHE.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
        } else {
            POOL.execute(new Runnable() {
                @Override
                public void run() {
                    final Bitmap bitmap = Thumbs.fetch(url);
                    if (bitmap == null) {
                        return;
                    }
                    Thumbs.CACHE.put(url, bitmap);
                    view.post(new Runnable() {
                        @Override
                        public void run() {
                            if (url.equals(view.getTag())) {
                                view.setImageBitmap(bitmap);
                            }
                        }
                    });
                }
            });
        }
    }

    public static Bitmap fetch(String url) {
        Response response = null;
        try {
            Request request = new Request.Builder().url(url).header("User-Agent", Net.AGENTS[0]).build();
            response = Net.client().newCall(request).execute();
            if (response.isSuccessful() && response.body() != null) {
                InputStream in = response.body().byteStream();
                ByteArrayOutputStream raw = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int total = 0;
                while (true) {
                    int n = in.read(buf);
                    if (n < 0) {
                        break;
                    }
                    total += n;
                    if (total > 1500000) {
                        if (response != null) {
                            response.close();
                        }
                        return null;
                    }
                    raw.write(buf, 0, n);
                }
            }
            return null;
        } catch (Exception e) {
            if (response != null) {
                response.close();
            }
            return null;
        } catch (Throwable th) {
            if (response != null) {
                response.close();
            }
            throw th;
        }
    }
}
