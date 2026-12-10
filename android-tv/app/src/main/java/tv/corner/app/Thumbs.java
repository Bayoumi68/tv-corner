package tv.corner.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import okhttp3.Request;
import okhttp3.Response;

public final class Thumbs {
    private static final int QUEUE_CAP = 12;
    private static final ArrayDeque<Runnable> QUEUE = new ArrayDeque<Runnable>();
    private static final Map<String, Bitmap> CACHE = Collections.synchronizedMap(new LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
            return size() > 36;
        }
    });

    static {
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                while (true) {
                    Runnable job;
                    synchronized (QUEUE) {
                        while (QUEUE.isEmpty()) {
                            try {
                                QUEUE.wait();
                            } catch (InterruptedException ignored) {
                                return;
                            }
                        }
                        job = QUEUE.removeLast();
                    }
                    try {
                        job.run();
                    } catch (OutOfMemoryError oom) {
                        trim();
                    }
                }
            }
        }, "thumbs");
        worker.setDaemon(true);
        worker.start();
    }

    private Thumbs() {}

    public static void trim() {
        CACHE.clear();
    }

    public static void load(final ImageView view, final String url) {
        view.setImageDrawable(null);
        view.setTag(url);
        if (url == null || url.length() == 0 || !url.startsWith("http")) return;
        Bitmap cached = CACHE.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        enqueue(new Runnable() {
            @Override
            public void run() {
                if (!url.equals(view.getTag())) return;
                final Bitmap bitmap;
                try {
                    bitmap = fetch(url);
                } catch (OutOfMemoryError oom) {
                    trim();
                    return;
                }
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

    private static void enqueue(Runnable job) {
        synchronized (QUEUE) {
            while (QUEUE.size() >= QUEUE_CAP) QUEUE.removeFirst();
            QUEUE.addLast(job);
            QUEUE.notifyAll();
        }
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
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (OutOfMemoryError oom) {
            trim();
            return null;
        } catch (Exception error) {
            return null;
        } finally {
            if (response != null) response.close();
        }
    }
}
