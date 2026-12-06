package tv.corner.app;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

public final class Catalog {
    public static final int CAP = 5000;

    public final List<Channel> channels;
    public final String title;
    public final boolean truncated;

    private Catalog(List<Channel> channels, String title, boolean truncated) {
        this.channels = channels;
        this.title = title;
        this.truncated = truncated;
    }

    public static Catalog loadSection(Context context, Store store, String section, boolean force) throws Exception {
        File cache = new File(context.getFilesDir(), "posters-" + section + ".json");
        if (!force && cache.isFile() && cache.length() > 2) {
            try {
                return fromCache(readFile(cache));
            } catch (Exception ignored) {
            }
        }
        Catalog fresh = fetchSection(store, section);
        writeFile(cache, toCache(fresh));
        return fresh;
    }

    public static List<Channel> cached(Context context, String section) {
        File cache = new File(context.getFilesDir(), "posters-" + section + ".json");
        if (!cache.isFile() || cache.length() < 3) return new ArrayList<Channel>();
        try {
            return fromCache(readFile(cache)).channels;
        } catch (Exception error) {
            return new ArrayList<Channel>();
        }
    }

    public static List<Channel> seriesEpisodes(Store store, String seriesId) throws Exception {
        String panel = serverBase(store.server);
        JSONObject info = new JSONObject(get(api(panel, store.username, store.password, null)));
        String origin = origin(panel, info.optJSONObject("server_info"));
        HttpUrl url = HttpUrl.parse(panel + "/player_api.php");
        if (url == null) throw new Exception("That server address is not valid");
        url = url.newBuilder()
                .addQueryParameter("username", store.username)
                .addQueryParameter("password", store.password)
                .addQueryParameter("action", "get_series_info")
                .addQueryParameter("series_id", seriesId)
                .build();
        JSONObject body = new JSONObject(get(url.toString()));
        JSONObject episodes = body.optJSONObject("episodes");
        List<Channel> out = new ArrayList<Channel>();
        if (episodes == null) return out;
        JSONArray names = episodes.names();
        if (names == null) return out;
        for (int i = 0; i < names.length(); i++) {
            String season = names.optString(i);
            JSONArray rows = episodes.optJSONArray(season);
            if (rows == null) continue;
            for (int j = 0; j < rows.length(); j++) {
                JSONObject row = rows.optJSONObject(j);
                if (row == null) continue;
                String id = row.optString("id", "");
                if (id.length() == 0) continue;
                String ext = row.optString("container_extension", "mkv").toLowerCase().replaceAll("[^a-z0-9]", "");
                if (ext.isEmpty()) ext = "mkv";
                String title = row.optString("title", "Episode " + row.optString("episode_num", String.valueOf(j + 1)));
                String play = origin + "/series/" + enc(store.username) + "/" + enc(store.password) + "/" + enc(id) + "." + ext;
                String image = picture(row, origin);
                out.add(new Channel("episode:" + id, "E" + row.optString("episode_num", String.valueOf(j + 1)) + " · " + title, "Season " + season, play, out.size() + 1, image));
            }
        }
        return out;
    }

    private static Catalog fetchSection(Store store, String section) throws Exception {
        if ("m3u".equals(store.kind)) {
            if (!"live".equals(section)) return new Catalog(new ArrayList<Channel>(), "Playlist", false);
            return loadM3u(store.m3u);
        }
        String panel = serverBase(store.server);
        JSONObject info = new JSONObject(get(api(panel, store.username, store.password, null)));
        JSONObject userInfo = info.optJSONObject("user_info");
        if (userInfo == null) throw new Exception("The server did not return login details");
        String status = userInfo.optString("status", "").toLowerCase();
        if ("expired".equals(status)) throw new Exception("The subscription on this server has expired");
        if ("banned".equals(status) || "disabled".equals(status)) throw new Exception("This account is disabled on the server");
        if ("0".equals(String.valueOf(userInfo.opt("auth")))) {
            throw new Exception("The server refused the login. Check the address, username, and password");
        }
        String origin = origin(panel, info.optJSONObject("server_info"));
        List<Channel> channels = new ArrayList<Channel>();
        if ("live".equals(section)) {
            Map<String, String> groups = categories(get(api(panel, store.username, store.password, "get_live_categories")));
            addLive(channels, get(api(panel, store.username, store.password, "get_live_streams")), groups, origin, store.username, store.password);
        } else if ("vod".equals(section)) {
            Map<String, String> groups = categories(get(api(panel, store.username, store.password, "get_vod_categories")));
            addVod(channels, get(api(panel, store.username, store.password, "get_vod_streams")), groups, origin, store.username, store.password);
        } else {
            Map<String, String> groups = categories(get(api(panel, store.username, store.password, "get_series_categories")));
            addSeries(channels, get(api(panel, store.username, store.password, "get_series")), groups, origin);
        }
        if (channels.isEmpty()) throw new Exception("This section is empty");
        String title = "Server";
        HttpUrl panelUrl = HttpUrl.parse(panel);
        if (panelUrl != null && panelUrl.host() != null) title = panelUrl.host();
        return new Catalog(channels, title, channels.size() >= CAP);
    }

    private static void addSeries(List<Channel> out, String json, Map<String, String> groups, String origin) {
        for (JSONObject row : ordered(json, groups)) {
            if (out.size() >= CAP || row.isNull("series_id")) continue;
            String id = String.valueOf(row.opt("series_id"));
            out.add(new Channel("series:" + id, row.optString("name"), groupName(groups, row, "Series"), "", out.size() + 1, picture(row, origin)));
        }
    }

    private static String toCache(Catalog catalog) {
        JSONArray rows = new JSONArray();
        for (Channel channel : catalog.channels) {
            JSONObject row = new JSONObject();
            try {
                row.put("id", channel.id);
                row.put("name", channel.name);
                row.put("group", channel.group);
                row.put("url", channel.url);
                row.put("number", channel.number);
                row.put("icon", channel.icon);
                rows.put(row);
            } catch (Exception ignored) {
            }
        }
        JSONObject root = new JSONObject();
        try {
            root.put("title", catalog.title);
            root.put("truncated", catalog.truncated);
            root.put("channels", rows);
        } catch (Exception ignored) {
        }
        return root.toString();
    }

    private static Catalog fromCache(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray rows = root.optJSONArray("channels");
        List<Channel> channels = new ArrayList<Channel>();
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) continue;
                channels.add(new Channel(row.optString("id"), row.optString("name"), row.optString("group"), row.optString("url"), row.optInt("number"), row.optString("icon")));
            }
        }
        if (channels.isEmpty()) throw new Exception("empty cache");
        return new Catalog(channels, root.optString("title", "Server"), root.optBoolean("truncated"));
    }

    private static String readFile(File file) throws Exception {
        FileInputStream in = new FileInputStream(file);
        try {
            byte[] data = new byte[(int) file.length()];
            int off = 0;
            while (off < data.length) {
                int n = in.read(data, off, data.length - off);
                if (n < 0) break;
                off += n;
            }
            return new String(data, "UTF-8");
        } finally {
            in.close();
        }
    }

    private static void writeFile(File file, String text) {
        try {
            FileOutputStream out = new FileOutputStream(file);
            try {
                out.write(text.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Exception ignored) {
        }
    }

    public static Catalog loadXtream(String server, String username, String password) throws Exception {
        String user = username == null ? "" : username.trim();
        String pass = password == null ? "" : password;
        if (user.isEmpty() || pass.isEmpty()) throw new Exception("Enter the username and password");
        String panel = serverBase(server);
        try {
            return pullApi(panel, user, pass);
        } catch (Exception first) {
            HttpUrl m3u = HttpUrl.parse(panel + "/get.php");
            if (m3u == null) throw first;
            m3u = m3u.newBuilder()
                    .addQueryParameter("username", user)
                    .addQueryParameter("password", pass)
                    .addQueryParameter("type", "m3u_plus")
                    .addQueryParameter("output", "m3u8")
                    .build();
            try {
                return loadM3u(m3u.toString());
            } catch (Exception ignored) {
                throw first;
            }
        }
    }

    public static Catalog loadM3u(String raw) throws Exception {
        String target = raw == null ? "" : raw.trim();
        if (target.isEmpty()) throw new Exception("Paste the playlist link");
        if (!target.startsWith("http://") && !target.startsWith("https://")) target = "http://" + target;
        String text = get(target);
        if (!text.contains("#EXTM3U") && !text.contains("#EXTINF")) {
            throw new Exception("That file is not a channel list");
        }
        List<Channel> channels = parseM3u(text);
        if (channels.isEmpty()) throw new Exception("The playlist is empty");
        String title = "Playlist";
        HttpUrl url = HttpUrl.parse(target);
        if (url != null && url.host() != null) title = url.host();
        return new Catalog(channels, title, channels.size() >= CAP);
    }

    private static Catalog pullApi(String panel, String user, String pass) throws Exception {
        JSONObject info = new JSONObject(get(api(panel, user, pass, null)));
        JSONObject userInfo = info.optJSONObject("user_info");
        if (userInfo == null) throw new Exception("The server did not return login details");
        String status = userInfo.optString("status", "").toLowerCase();
        if ("expired".equals(status)) throw new Exception("The subscription on this server has expired");
        if ("banned".equals(status) || "disabled".equals(status)) {
            throw new Exception("This account is disabled on the server");
        }
        if ("0".equals(String.valueOf(userInfo.opt("auth")))) {
            throw new Exception("The server refused the login. Check the address, username, and password");
        }
        String origin = origin(panel, info.optJSONObject("server_info"));
        Map<String, String> liveMap = categories(get(api(panel, user, pass, "get_live_categories")));
        Map<String, String> vodMap = categories(get(api(panel, user, pass, "get_vod_categories")));
        List<Channel> channels = new ArrayList<Channel>();
        addLive(channels, get(api(panel, user, pass, "get_live_streams")), liveMap, origin, user, pass);
        addVod(channels, get(api(panel, user, pass, "get_vod_streams")), vodMap, origin, user, pass);
        if (channels.isEmpty()) throw new Exception("The server returned no channels");
        String title = "Server";
        HttpUrl panelUrl = HttpUrl.parse(panel);
        if (panelUrl != null && panelUrl.host() != null) title = panelUrl.host();
        return new Catalog(channels, title, channels.size() >= CAP);
    }

    private static void addLive(List<Channel> out, String json, Map<String, String> groups, String origin, String user, String pass) {
        for (JSONObject row : ordered(json, groups)) {
            if (out.size() >= CAP) return;
            String id = String.valueOf(row.opt("stream_id"));
            String group = groupName(groups, row, "Uncategorized");
            int number = row.has("num") ? row.optInt("num", out.size() + 1) : out.size() + 1;
            String url = origin + "/live/" + enc(user) + "/" + enc(pass) + "/" + enc(id) + ".m3u8";
            out.add(new Channel("live:" + id, row.optString("name"), group, url, number, picture(row, origin)));
        }
    }

    private static void addVod(List<Channel> out, String json, Map<String, String> groups, String origin, String user, String pass) {
        for (JSONObject row : ordered(json, groups)) {
            if (out.size() >= CAP) return;
            String id = String.valueOf(row.opt("stream_id"));
            String ext = row.optString("container_extension", "mp4").toLowerCase().replaceAll("[^a-z0-9]", "");
            if (ext.isEmpty()) ext = "mp4";
            String group = groupName(groups, row, "Movies");
            String url = origin + "/movie/" + enc(user) + "/" + enc(pass) + "/" + enc(id) + "." + ext;
            out.add(new Channel("vod:" + id, row.optString("name"), group, url, out.size() + 1, picture(row, origin)));
        }
    }

    private static String picture(JSONObject row, String origin) {
        String raw = first(row, "stream_icon", "cover", "cover_big", "movie_image", "logo", "icon");
        JSONObject info = row.optJSONObject("info");
        if (raw.length() == 0 && info != null) raw = first(info, "movie_image", "cover_big", "cover", "stream_icon");
        raw = raw.trim().replace("\\/", "/");
        if (raw.length() == 0 || "null".equalsIgnoreCase(raw)) return "";
        if (raw.startsWith("http://") || raw.startsWith("https://")) return raw;
        if (raw.startsWith("//")) return "http:" + raw;
        if (origin == null || origin.length() == 0) return "";
        if (!raw.startsWith("/")) raw = "/" + raw;
        return origin + raw;
    }

    private static String first(JSONObject row, String... keys) {
        for (String key : keys) {
            String value = row.optString(key, "").trim();
            if (value.length() > 0 && !"null".equalsIgnoreCase(value)) return value;
        }
        return "";
    }

    private static String groupName(Map<String, String> groups, JSONObject row, String fallback) {
        String key = String.valueOf(row.opt("category_id"));
        return groups.containsKey(key) ? groups.get(key) : fallback;
    }

    private static List<JSONObject> ordered(String json, Map<String, String> groups) {
        JSONArray rows = array(json);
        Map<String, List<JSONObject>> buckets = new java.util.LinkedHashMap<String, List<JSONObject>>();
        for (String id : groups.keySet()) buckets.put(id, new ArrayList<JSONObject>());
        List<JSONObject> other = new ArrayList<JSONObject>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            if (row.isNull("stream_id") && row.isNull("series_id")) continue;
            String cat = String.valueOf(row.opt("category_id"));
            List<JSONObject> bucket = buckets.get(cat);
            if (bucket == null) other.add(row);
            else bucket.add(row);
        }
        List<JSONObject> out = new ArrayList<JSONObject>();
        for (List<JSONObject> bucket : buckets.values()) out.addAll(bucket);
        out.addAll(other);
        return out;
    }

    private static Map<String, String> categories(String json) {
        Map<String, String> map = new java.util.LinkedHashMap<String, String>();
        JSONArray rows = array(json);
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null || row.isNull("category_id")) continue;
            String name = row.optString("category_name", "").trim();
            map.put(String.valueOf(row.opt("category_id")), name.isEmpty() ? "Uncategorized" : name);
        }
        return map;
    }

    private static JSONArray array(String json) {
        try {
            String trimmed = json.trim();
            if (trimmed.startsWith("[")) return new JSONArray(trimmed);
        } catch (Exception ignored) {
        }
        return new JSONArray();
    }

    private static String origin(String panel, JSONObject info) {
        if (info == null) return panel;
        String host = info.optString("url", "");
        String protocol = "https".equals(info.optString("server_protocol")) ? "https" : "http";
        String port = "https".equals(protocol) ? info.optString("https_port", info.optString("port", "")) : info.optString("port", "");
        if (!host.isEmpty() && !port.isEmpty() && !"0".equals(port)) return protocol + "://" + host + ":" + port;
        return panel;
    }

    private static String api(String panel, String user, String pass, String action) {
        HttpUrl base = HttpUrl.parse(panel + "/player_api.php");
        if (base == null) return panel;
        HttpUrl.Builder b = base.newBuilder()
                .addQueryParameter("username", user)
                .addQueryParameter("password", pass);
        if (action != null) b.addQueryParameter("action", action);
        return b.build().toString();
    }

    private static List<Channel> parseM3u(String text) {
        String[] lines = text.split("\\r?\\n");
        List<Channel> channels = new ArrayList<Channel>();
        String name = null;
        String group = "Uncategorized";
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.startsWith("#EXTINF")) {
                group = "Uncategorized";
                int g = trimmed.toLowerCase().indexOf("group-title=\"");
                if (g >= 0) {
                    int start = g + 13;
                    int end = trimmed.indexOf('"', start);
                    if (end > start) group = trimmed.substring(start, end);
                }
                int comma = trimmed.lastIndexOf(',');
                name = comma >= 0 ? trimmed.substring(comma + 1).trim() : "Untitled";
                continue;
            }
            if (trimmed.startsWith("#") || name == null) continue;
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                name = null;
                continue;
            }
            channels.add(new Channel("m3u:" + trimmed.hashCode(), name, group, trimmed, channels.size() + 1));
            name = null;
            if (channels.size() >= CAP) break;
        }
        return channels;
    }

    private static String serverBase(String input) throws Exception {
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) throw new Exception("Enter the server address");
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) trimmed = "http://" + trimmed;
        HttpUrl url = HttpUrl.parse(trimmed);
        if (url == null || url.host() == null) throw new Exception("That server address is not valid");
        String path = url.encodedPath().replaceAll("/(player_api|get|xmltv)\\.php$", "");
        if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        return url.scheme() + "://" + url.host() + (url.port() != HttpUrl.defaultPort(url.scheme()) ? ":" + url.port() : "") + path;
    }

    private static String get(String url) throws Exception {
        Exception last = null;
        for (String agent : Net.AGENTS) {
            Request request = new Request.Builder().url(url).header("User-Agent", agent).header("Accept", "*/*").build();
            Response response = null;
            try {
                response = Net.client().newCall(request).execute();
                int code = response.code();
                if (code == 403 || code == 401) {
                    last = new Exception("The server refused the connection. Check the address, username, and password.");
                    continue;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    throw new Exception("The server responded with " + code);
                }
                String text = response.body().string();
                if (text.length() > 8_000_000) throw new Exception("The server response is too large");
                return text;
            } catch (Exception error) {
                String message = error.getMessage() == null ? "" : error.getMessage();
                if (message.startsWith("The server")) throw error;
                last = error;
            } finally {
                if (response != null) response.close();
            }
        }
        if (last != null && last.getMessage() != null) throw last;
        throw new Exception("Could not reach the server");
    }

    private static String enc(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (Exception error) {
            return value;
        }
    }
}
