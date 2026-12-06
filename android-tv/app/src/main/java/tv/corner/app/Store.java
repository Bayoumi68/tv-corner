package tv.corner.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

public final class Store {
    private static final String PREF = "tvcorner";

    public String kind = "";
    public String server = "";
    public String username = "";
    public String password = "";
    public String m3u = "";

    public boolean saved() {
        return "m3u".equals(kind) ? m3u.length() > 0 : server.length() > 0 && username.length() > 0;
    }

    public static Store load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        Store store = new Store();
        store.kind = prefs.getString("kind", "");
        store.server = prefs.getString("server", "");
        store.username = prefs.getString("username", "");
        store.password = prefs.getString("password", "");
        store.m3u = prefs.getString("m3u", "");
        return store;
    }

    public void save(Context context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString("kind", kind)
                .putString("server", server)
                .putString("username", username)
                .putString("password", password)
                .putString("m3u", m3u)
                .apply();
    }

    public boolean isFav(Context context, String id) {
        return favs(context).contains(id);
    }

    public void toggleFav(Context context, String id) {
        Set<String> next = favs(context);
        if (next.contains(id)) next.remove(id);
        else next.add(id);
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putStringSet("favs", next).apply();
    }

    public static Set<String> favs(Context context) {
        Set<String> saved = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getStringSet("favs", null);
        return saved == null ? new HashSet<String>() : new HashSet<String>(saved);
    }
}
