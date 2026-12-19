package tv.corner.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public final class History {
    private static final String PREF = "tvcorner";
    private static final int LIMIT = 40;

    private History() {}

    public static void watched(Context context, String section, Channel channel, int positionMs, int durationMs, int watchedMs) {
        if (channel == null || channel.id.length() == 0 || watchedMs < 20000) return;
        boolean live = channel.id.startsWith("live:");
        boolean finished = !live && durationMs > 60000 && positionMs >= durationMs - 25000;
        int kept = finished ? 0 : Math.max(0, positionMs);
        saveLast(context, section, channel, kept);
        if (finished) {
            forget(context, channel.id);
            return;
        }
        remember(context, section, channel, live ? 0 : kept);
    }

    public static void forget(Context context, String id) {
        try {
            JSONArray old = read(context);
            JSONArray next = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.optJSONObject(i);
                if (item == null || id.equals(item.optString("id"))) continue;
                next.put(item);
            }
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("history", next.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static Channel last(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String id = prefs.getString("last_id", "");
        String url = Catalog.expose(Store.load(context), prefs.getString("last_url", ""));
        if (id.length() == 0 || url.length() == 0) return null;
        return new Channel(id, prefs.getString("last_name", ""), prefs.getString("last_group", ""), url, 0, prefs.getString("last_icon", ""));
    }

    public static int lastPosition(Context context) {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("last_position", 0);
    }

    private static void saveLast(Context context, String section, Channel channel, int positionMs) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString("last_id", channel.id)
                .putString("last_name", channel.name)
                .putString("last_group", channel.group)
                .putString("last_url", Catalog.hide(Store.load(context), channel.url))
                .putString("last_icon", channel.icon)
                .putString("last_section", section)
                .putInt("last_position", Math.max(0, positionMs))
                .apply();
    }

    public static void remember(Context context, String section, Channel channel, int positionMs) {
        if (channel == null || channel.id.length() == 0) return;
        try {
            JSONArray next = new JSONArray();
            JSONObject row = new JSONObject();
            row.put("section", section);
            row.put("id", channel.id);
            row.put("name", channel.name);
            row.put("group", channel.group);
            row.put("url", Catalog.hide(Store.load(context), channel.url));
            row.put("icon", channel.icon);
            row.put("number", channel.number);
            row.put("series", channel.series == null ? "" : channel.series);
            row.put("position", Math.max(0, positionMs));
            next.put(row);
            JSONArray old = read(context);
            for (int i = 0; i < old.length() && next.length() < LIMIT; i++) {
                JSONObject item = old.optJSONObject(i);
                if (item == null || channel.id.equals(item.optString("id"))) continue;
                // One entry per series: a newer episode replaces the older one.
                String series = channel.series == null ? "" : channel.series;
                if (series.length() > 0 && series.equals(item.optString("series", ""))) continue;
                next.put(item);
            }
            context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("history", next.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    // Tag older saved episodes with their series and keep only the newest one.
    public static void collapse(Context context, String seriesId, List<Channel> episodes) {
        if (seriesId == null || seriesId.length() == 0 || episodes == null || episodes.isEmpty()) return;
        try {
            java.util.Set<String> ids = new java.util.HashSet<String>();
            for (Channel episode : episodes) ids.add(episode.id);
            JSONArray old = read(context);
            JSONArray next = new JSONArray();
            boolean kept = false;
            boolean changed = false;
            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.optJSONObject(i);
                if (item == null) continue;
                boolean mine = ids.contains(item.optString("id")) || seriesId.equals(item.optString("series", ""));
                if (mine) {
                    if (kept) {
                        changed = true;
                        continue;
                    }
                    kept = true;
                    if (!seriesId.equals(item.optString("series", ""))) {
                        item.put("series", seriesId);
                        changed = true;
                    }
                }
                next.put(item);
            }
            if (changed) context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("history", next.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static int position(Context context, String id) {
        JSONArray rows = read(context);
        for (int i = 0; i < rows.length(); i++) {
            JSONObject item = rows.optJSONObject(i);
            if (item != null && id.equals(item.optString("id"))) return item.optInt("position", 0);
        }
        return 0;
    }

    // The series a saved episode belongs to, read fresh from storage.
    public static String seriesOf(Context context, String id) {
        JSONArray rows = read(context);
        for (int i = 0; i < rows.length(); i++) {
            JSONObject item = rows.optJSONObject(i);
            if (item != null && id.equals(item.optString("id"))) return item.optString("series", "");
        }
        return "";
    }

    public static List<Channel> list(Context context, String section) {
        List<Channel> out = new ArrayList<Channel>();
        JSONArray rows = read(context);
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject item = rows.optJSONObject(i);
            if (item == null || !section.equals(item.optString("section"))) continue;
            String key = item.optString("series", "");
            if (key.length() == 0) key = item.optString("id");
            if (!seen.add(key) || !seen.add("id:" + item.optString("id"))) continue;
            Channel row = new Channel(
                    item.optString("id"),
                    item.optString("name"),
                    "Continue watching",
                    Catalog.expose(Store.load(context), item.optString("url")),
                    item.optInt("number"),
                    item.optString("icon"));
            row.series = item.optString("series", "");
            out.add(row);
        }
        return out;
    }

    private static JSONArray read(Context context) {
        try {
            return new JSONArray(context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("history", "[]"));
        } catch (Exception error) {
            return new JSONArray();
        }
    }
}
