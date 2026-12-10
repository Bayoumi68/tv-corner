package tv.corner.app;

import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;

public final class Net {
    public static final String[] AGENTS = {
        "Lavf/60.16.100",
        "okhttp/4.12.0",
        "TiviMate/5.0.4"
    };

    private static OkHttpClient client;

    private Net() {}

    public static String cleanUrl(String raw) {
        if (raw == null) return null;
        String url = raw.trim();
        int pipe = url.indexOf('|');
        if (pipe > 0) url = url.substring(0, pipe).trim();
        url = url.replace(" ", "%20");
        String lower = url.toLowerCase(java.util.Locale.US);
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("rtsp://")) return url;
        return null;
    }

    public static OkHttpClient client() {
        if (client == null) {
            client = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .writeTimeout(10, TimeUnit.SECONDS)
                    .callTimeout(30, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(false)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build();
        }
        return client;
    }
}
