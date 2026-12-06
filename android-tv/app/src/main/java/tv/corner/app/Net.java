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

    public static OkHttpClient client() {
        if (client == null) {
            client = new OkHttpClient.Builder()
                    .connectTimeout(20, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build();
        }
        return client;
    }
}
