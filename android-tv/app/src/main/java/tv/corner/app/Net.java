package tv.corner.app;

import java.util.Locale;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;

public final class Net {
    public static final String[] AGENTS = {"Lavf/60.16.100", "okhttp/4.12.0", "TiviMate/5.0.4"};
    private static OkHttpClient client;

    private Net() {
    }

    public static String cleanUrl(String raw) {
        if (raw == null) {
            return null;
        }
        String url = raw.trim();
        int pipe = url.indexOf(124);
        if (pipe > 0) {
            url = url.substring(0, pipe).trim();
        }
        String url2 = url.replace(" ", "%20");
        String lower = url2.toLowerCase(Locale.US);
        if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("rtsp://")) {
            return null;
        }
        return url2;
    }

    public static OkHttpClient client() {
        if (client == null) {
            client = new OkHttpClient.Builder().connectTimeout(20L, TimeUnit.SECONDS).readTimeout(60L, TimeUnit.SECONDS).followRedirects(true).followSslRedirects(true).build();
        }
        return client;
    }
}
