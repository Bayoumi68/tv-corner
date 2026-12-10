package tv.corner.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;

public final class Store {
    private static final String PREF = "tvcorner";
    public String kind = "";
    public String server = "";
    public String username = "";
    public String password = "";
    public String m3u = "";
    public final List<String> playlists = new ArrayList();

    public boolean saved() {
        if ("m3u".equals(this.kind)) {
            if (this.m3u.length() > 0) {
                return true;
            }
        } else if (this.server.length() > 0 && this.username.length() > 0) {
            return true;
        }
        return false;
    }

    public static Store load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF, 0);
        Store store = new Store();
        store.kind = prefs.getString("kind", "");
        store.server = prefs.getString("server", "");
        store.username = prefs.getString("username", "");
        store.password = prefs.getString("password", "");
        store.m3u = prefs.getString("m3u", "");
        store.readPlaylists(prefs.getString("playlists", "[]"));
        return store;
    }

    public boolean upsertPlaylist(Context context, String path) {
        boolean had = this.playlists.contains(path);
        if (!had) {
            this.playlists.add(path);
        }
        save(context);
        return had;
    }

    public void removePlaylist(Context context, String path) {
        this.playlists.remove(path);
        save(context);
    }

    private void readPlaylists(String raw) {
        this.playlists.clear();
        try {
            JSONArray rows = new JSONArray(raw);
            for (int i = 0; i < rows.length(); i++) {
                String path = rows.optString(i, "");
                if (path.length() > 0 && !this.playlists.contains(path)) {
                    this.playlists.add(path);
                }
            }
        } catch (Exception e) {
        }
    }

    private String writePlaylists() {
        JSONArray rows = new JSONArray();
        for (String path : this.playlists) {
            rows.put(path);
        }
        return rows.toString();
    }

    public void save(Context context) {
        context.getSharedPreferences(PREF, 0).edit().putString("kind", this.kind).putString("server", this.server).putString("username", this.username).putString("password", this.password).putString("m3u", this.m3u).putString("playlists", writePlaylists()).apply();
    }

    public boolean isFav(Context context, String id) {
        return favs(context).contains(id);
    }

    public void toggleFav(Context context, String id) {
        Set<String> next = favs(context);
        if (next.contains(id)) {
            next.remove(id);
        } else {
            next.add(id);
        }
        context.getSharedPreferences(PREF, 0).edit().putStringSet("favs", next).apply();
    }

    public static Set<String> favs(Context context) {
        Set<String> saved = context.getSharedPreferences(PREF, 0).getStringSet("favs", null);
        return saved == null ? new HashSet() : new HashSet(saved);
    }
}
