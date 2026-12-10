package tv.corner.app;

import android.content.Context;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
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
    private static final long TTL_MS = 18L * 60L * 60L * 1000L;

    public interface Progress {
        void onProgress(long read, long total);
    }

    private static Progress progress;

    public static void setProgress(Progress callback) {
        progress = callback;
    }

    public static void clearCache(Context context) {
        File[] files = context.getFilesDir().listFiles();
        if (files == null) return;
        for (int i = 0; i < files.length; i++) {
            if (files[i].getName().startsWith("posters-")) files[i].delete();
        }
    }

    public static String guide(Store store, String channelId) {
        if (store == null || channelId == null || !channelId.startsWith("live:") || "m3u".equals(store.kind)) return "";
        String cached = guides.get(channelId);
        if (cached != null) return cached;
        String numeric = channelId.substring("live:".length());
        try {
            String panel = serverBase(store.server);
            HttpUrl url = HttpUrl.parse(panel + "/player_api.php");
            if (url == null) return "";
            url = url.newBuilder()
                    .addQueryParameter("username", store.username)
                    .addQueryParameter("password", store.password)
                    .addQueryParameter("action", "get_short_epg")
                    .addQueryParameter("stream_id", numeric)
                    .addQueryParameter("limit", "2")
                    .build();
            String raw = get(url.toString()).trim();
            JSONArray rows;
            if (raw.startsWith("[")) rows = new JSONArray(raw);
            else rows = new JSONObject(raw).optJSONArray("epg_listings");
            String now = listing(rows, 0);
            String next = listing(rows, 1);
            String text = "";
            if (now.length() > 0) text = "Now  " + now;
            if (next.length() > 0) text = text.length() == 0 ? "Next  " + next : text + "\nNext  " + next;
            if (text.length() == 0) text = "";
            guides.put(channelId, text);
            return text;
        } catch (Exception error) {
            guides.put(channelId, "");
            return "";
        }
    }

    private static final Map<String, String> guides = new HashMap<String, String>();

    private static String listing(JSONArray rows, int index) {
        if (rows == null || index >= rows.length()) return "";
        JSONObject row = rows.optJSONObject(index);
        if (row == null) return "";
        String title = decodeMaybe(row.optString("title", ""));
        String start = row.optString("start", "");
        if (start.length() >= 16) start = start.substring(11, 16);
        if (title.length() == 0) return "";
        return start.length() > 0 ? start + "  " + title : title;
    }

    private static String decodeMaybe(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.length() < 8 || value.indexOf(' ') >= 0) return plain(value);
        try {
            byte[] data = android.util.Base64.decode(value, android.util.Base64.DEFAULT);
            String text = new String(data, "UTF-8").trim();
            if (text.length() == 0) return plain(value);
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) < 9) return plain(value);
            }
            return plain(text);
        } catch (Exception ignored) {
            return plain(value);
        }
    }

    public final List<Channel> channels;
    public final String title;
    public final boolean truncated;
    public final String source;

    private Catalog(List<Channel> channels, String title, boolean truncated) {
        this(channels, title, truncated, "");
    }

    private Catalog(List<Channel> channels, String title, boolean truncated, String source) {
        this.channels = channels;
        this.title = title;
        this.truncated = truncated;
        this.source = source == null ? "" : source;
    }

    public static Catalog loadSection(Context context, Store store, String section, boolean force) throws Exception {
        File cache = new File(context.getFilesDir(), "posters-" + section + ".json");
        String source = sourceKey(store);
        Catalog saved = readSaved(cache, source, store);
        boolean fresh = saved != null && System.currentTimeMillis() - cache.lastModified() < TTL_MS;
        if (!force && fresh) return saved;
        try {
            Catalog loaded = fetchSection(store, section);
            Catalog stamped = new Catalog(loaded.channels, loaded.title, false, source);
            writeFile(cache, toCache(stamped, store));
            return stamped;
        } catch (Exception error) {
            if (saved != null) return saved;
            throw error;
        }
    }

    public static List<Channel> cached(Context context, String section) {
        File cache = new File(context.getFilesDir(), "posters-" + section + ".json");
        if (!cache.isFile() || cache.length() < 3) return new ArrayList<Channel>();
        try {
            return fromCache(readFile(cache), null, Store.load(context)).channels;
        } catch (Exception error) {
            return new ArrayList<Channel>();
        }
    }

    private static Catalog readSaved(File cache, String source, Store store) {
        if (!cache.isFile() || cache.length() < 3) return null;
        try {
            return fromCache(readFile(cache), source, store);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static String hide(Store store, String url) {
        if (url == null) return "";
        if (store == null || store.password == null || store.password.length() == 0) return url;
        String secret = enc(store.password);
        String out = url.replace("/" + secret + "/", "/{pass}/");
        if (!secret.equals(store.password)) out = out.replace("/" + store.password + "/", "/{pass}/");
        return out.replace("password=" + secret, "password={pass}");
    }

    public static String expose(Store store, String url) {
        if (url == null) return "";
        if (store == null || store.password == null) return url;
        String secret = enc(store.password);
        if (url.contains("/{pass}/") || url.contains("password={pass}")) {
            return url.replace("/{pass}/", "/" + secret + "/").replace("password={pass}", "password=" + secret);
        }
        return swapXtreamPassword(url, store.username, secret);
    }

    private static String swapXtreamPassword(String url, String user, String secret) {
        String[] markers = new String[] { "/live/", "/movie/", "/series/" };
        String encUser = enc(user == null ? "" : user);
        for (int m = 0; m < markers.length; m++) {
            int at = url.indexOf(markers[m]);
            if (at < 0) continue;
            int userStart = at + markers[m].length();
            int userEnd = url.indexOf('/', userStart);
            if (userEnd < 0) continue;
            int passEnd = url.indexOf('/', userEnd + 1);
            if (passEnd < 0) continue;
            String pathUser = url.substring(userStart, userEnd);
            if (user != null && user.length() > 0 && !pathUser.equals(user) && !pathUser.equals(encUser)) continue;
            return url.substring(0, userEnd + 1) + secret + url.substring(passEnd);
        }
        return url;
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
                Channel episode = new Channel("episode:" + id, "E" + row.optString("episode_num", String.valueOf(j + 1)) + " · " + title, "Season " + season, play, out.size() + 1, image);
                readDetails(episode, row);
                out.add(episode);
            }
        }
        return out;
    }

    public static void fillFacts(Store store, Channel channel) throws Exception {
        if (channel == null || "m3u".equals(store.kind)) return;
        if (channel.plot.length() > 0 && channel.cast.length() > 0 && channel.date.length() > 0) return;
        String kind = channel.id.startsWith("vod:") ? "vod" : channel.id.startsWith("series:") ? "series" : "";
        if (kind.length() == 0) return;
        String numeric = channel.id.substring(channel.id.indexOf(':') + 1);
        String panel = serverBase(store.server);
        HttpUrl url = HttpUrl.parse(panel + "/player_api.php");
        if (url == null) return;
        url = url.newBuilder()
                .addQueryParameter("username", store.username)
                .addQueryParameter("password", store.password)
                .addQueryParameter("action", "vod".equals(kind) ? "get_vod_info" : "get_series_info")
                .addQueryParameter("vod".equals(kind) ? "vod_id" : "series_id", numeric)
                .build();
        JSONObject body = new JSONObject(get(url.toString()));
        JSONObject info = body.optJSONObject("info");
        if (info != null) readDetails(channel, info);
        readDetails(channel, body);
    }

    private static Catalog fetchSection(Store store, String section) throws Exception {
        if ("m3u".equals(store.kind)) {
            if (!"live".equals(section)) return new Catalog(new ArrayList<Channel>(), "Playlist", false);
            Catalog main = loadM3u(store.m3u);
            List<Channel> all = new ArrayList<Channel>(main.channels);
            appendPlaylists(store, all);
            return new Catalog(all, main.title, false);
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
            addLive(channels, readRows(api(panel, store.username, store.password, "get_live_streams")), groups, origin, store.username, store.password);
        } else if ("vod".equals(section)) {
            Map<String, String> groups = categories(get(api(panel, store.username, store.password, "get_vod_categories")));
            addVod(channels, readRows(api(panel, store.username, store.password, "get_vod_streams")), groups, origin, store.username, store.password);
        } else {
            Map<String, String> groups = categories(get(api(panel, store.username, store.password, "get_series_categories")));
            addSeries(channels, readRows(api(panel, store.username, store.password, "get_series")), groups, origin);
        }
        if ("live".equals(section)) appendPlaylists(store, channels);
        if (channels.isEmpty()) throw new Exception("This section is empty");
        String title = "Server";
        HttpUrl panelUrl = HttpUrl.parse(panel);
        if (panelUrl != null && panelUrl.host() != null) title = panelUrl.host();
        return new Catalog(channels, title, false);
    }

    private static void addSeries(List<Channel> out, List<JSONObject> rows, Map<String, String> groups, String origin) {
        for (JSONObject row : ordered(rows, groups)) {
            if (row.isNull("series_id")) continue;
            String id = String.valueOf(row.opt("series_id"));
            Channel channel = new Channel("series:" + id, row.optString("name"), groupName(groups, row, "Series"), "", out.size() + 1, picture(row, origin));
            readDetails(channel, row);
            out.add(channel);
        }
    }

    private static String toCache(Catalog catalog, Store store) {
        JSONArray rows = new JSONArray();
        for (Channel channel : catalog.channels) {
            JSONObject row = new JSONObject();
            try {
                row.put("id", channel.id);
                row.put("name", channel.name);
                row.put("group", channel.group);
                row.put("url", hide(store, channel.url));
                row.put("number", channel.number);
                row.put("icon", channel.icon);
                row.put("plot", channel.plot);
                row.put("cast", channel.cast);
                row.put("date", channel.date);
                row.put("rating", channel.rating);
                rows.put(row);
            } catch (Exception ignored) {
            }
        }
        JSONObject root = new JSONObject();
        try {
            root.put("title", catalog.title);
            root.put("truncated", catalog.truncated);
            root.put("source", catalog.source);
            root.put("channels", rows);
        } catch (Exception ignored) {
        }
        return root.toString();
    }

    private static Catalog fromCache(String json, String expected, Store store) throws Exception {
        JSONObject root = new JSONObject(json);
        if (expected != null && !expected.equals(root.optString("source"))) throw new Exception("stale cache");
        JSONArray rows = root.optJSONArray("channels");
        List<Channel> channels = new ArrayList<Channel>();
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) continue;
                Channel channel = new Channel(row.optString("id"), row.optString("name"), row.optString("group"), expose(store, row.optString("url")), row.optInt("number"), row.optString("icon"));
                channel.plot = row.optString("plot", "");
                channel.cast = row.optString("cast", "");
                channel.date = row.optString("date", "");
                channel.rating = row.optString("rating", "");
                channels.add(channel);
            }
        }
        if (channels.isEmpty()) throw new Exception("empty cache");
        return new Catalog(channels, root.optString("title", "Server"), root.optBoolean("truncated"), root.optString("source", ""));
    }

    private static String sourceKey(Store store) {
        if (store == null) return "";
        String base = "m3u".equals(store.kind) ? "m3u|" + (store.m3u == null ? "" : store.m3u.trim()) : "xtream|" + store.server + "|" + store.username;
        StringBuilder key = new StringBuilder(base);
        for (String path : store.playlists) key.append("||").append(path);
        return key.toString();
    }

    private static void appendPlaylists(Store store, List<Channel> channels) {
        java.util.Set<String> used = new java.util.HashSet<String>();
        for (Channel channel : channels) used.add(channel.group);
        for (String path : store.playlists) {
            if ("m3u".equals(store.kind) && path.equals(store.m3u)) continue;
            Catalog extra;
            try {
                extra = loadM3u(path);
            } catch (Exception ignored) {
                continue;
            }
            String name = playlistTitle(path);
            if (used.contains(name)) name = name + " · playlist";
            used.add(name);
            for (Channel channel : extra.channels) {
                channels.add(new Channel("extra:" + path.hashCode() + ":" + channel.number, channel.name, name, channel.url, channel.number, channel.icon));
            }
        }
    }

    public static String playlistTitle(String path) {
        String name = new File(path == null ? "" : path).getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        return name.length() == 0 ? "Playlist" : name;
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
        String title = "Playlist";
        List<Channel> channels;
        if (target.startsWith("/")) {
            File file = new File(target);
            if (!file.isFile()) throw new Exception("Could not read that playlist");
            title = file.getName();
            BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            try {
                channels = parseM3u(reader);
            } finally {
                reader.close();
            }
        } else {
            if (!target.startsWith("http://") && !target.startsWith("https://")) target = "http://" + target;
            HttpUrl url = HttpUrl.parse(target);
            if (url != null && url.host() != null) title = url.host();
            channels = readM3u(target);
        }
        if (channels.isEmpty()) throw new Exception("The playlist is empty");
        return new Catalog(channels, title, false);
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
        addLive(channels, readRows(api(panel, user, pass, "get_live_streams")), liveMap, origin, user, pass);
        addVod(channels, readRows(api(panel, user, pass, "get_vod_streams")), vodMap, origin, user, pass);
        if (channels.isEmpty()) throw new Exception("The server returned no channels");
        String title = "Server";
        HttpUrl panelUrl = HttpUrl.parse(panel);
        if (panelUrl != null && panelUrl.host() != null) title = panelUrl.host();
        return new Catalog(channels, title, false);
    }

    private static void addLive(List<Channel> out, List<JSONObject> rows, Map<String, String> groups, String origin, String user, String pass) {
        for (JSONObject row : ordered(rows, groups)) {
            String id = String.valueOf(row.opt("stream_id"));
            String group = groupName(groups, row, "Uncategorized");
            int number = row.has("num") ? row.optInt("num", out.size() + 1) : out.size() + 1;
            String url = origin + "/live/" + enc(user) + "/" + enc(pass) + "/" + enc(id) + ".m3u8";
            Channel channel = new Channel("live:" + id, row.optString("name"), group, url, number, picture(row, origin));
            readDetails(channel, row);
            out.add(channel);
        }
    }

    private static void addVod(List<Channel> out, List<JSONObject> rows, Map<String, String> groups, String origin, String user, String pass) {
        for (JSONObject row : ordered(rows, groups)) {
            String id = String.valueOf(row.opt("stream_id"));
            String ext = row.optString("container_extension", "mp4").toLowerCase().replaceAll("[^a-z0-9]", "");
            if (ext.isEmpty()) ext = "mp4";
            String group = groupName(groups, row, "Movies");
            String url = origin + "/movie/" + enc(user) + "/" + enc(pass) + "/" + enc(id) + "." + ext;
            Channel channel = new Channel("vod:" + id, row.optString("name"), group, url, out.size() + 1, picture(row, origin));
            readDetails(channel, row);
            out.add(channel);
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

    private static void readDetails(Channel channel, JSONObject row) {
        if (channel == null || row == null) return;
        JSONObject info = row.optJSONObject("info");
        String plot = pick(row, "plot", "description", "plot_outline");
        if (plot.length() == 0 && info != null) plot = pick(info, "plot", "description", "plot_outline");
        if (plot.length() > 0) channel.plot = clip(plain(plot));
        String cast = pick(row, "cast", "actors", "actor");
        if (cast.length() == 0 && info != null) cast = pick(info, "cast", "actors", "actor");
        if (cast.length() > 0) channel.cast = clip(plain(cast));
        String date = pick(row, "releasedate", "release_date", "releaseDate", "year", "date");
        if (date.length() == 0 && info != null) date = pick(info, "releasedate", "release_date", "releaseDate", "year", "date");
        if (date.length() > 10 && date.charAt(10) == ' ') date = date.substring(0, 10);
        if (date.length() > 0 && !"0".equals(date)) channel.date = date;
        String rating = pick(row, "rating", "rating_5based");
        if (rating.length() == 0 && info != null) rating = pick(info, "rating", "rating_5based");
        if ("0".equals(rating) || "0.0".equals(rating) || "0.00".equals(rating)) rating = "";
        if ("n/a".equalsIgnoreCase(rating)) rating = "";
        if (rating.length() > 0) channel.rating = rating;
    }

    private static String pick(JSONObject row, String... keys) {
        for (String key : keys) {
            Object raw = row.opt(key);
            if (raw instanceof JSONArray) {
                JSONArray array = (JSONArray) raw;
                StringBuilder joined = new StringBuilder();
                for (int i = 0; i < array.length(); i++) {
                    String item = array.optString(i, "").trim();
                    if (item.length() == 0 || "null".equalsIgnoreCase(item)) continue;
                    if (joined.length() > 0) joined.append(", ");
                    joined.append(item);
                }
                if (joined.length() > 0) return joined.toString();
                continue;
            }
            String value = row.optString(key, "").trim();
            if (value.length() > 0 && !"null".equalsIgnoreCase(value) && !"n/a".equalsIgnoreCase(value)) return value;
        }
        return "";
    }

    private static String plain(String value) {
        return value.replaceAll("<[^>]+>", " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
    private static String clip(String value) {
        return value.length() > 900 ? value.substring(0, 900).trim() : value;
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

    private static List<JSONObject> ordered(List<JSONObject> rows, Map<String, String> groups) {
        Map<String, List<JSONObject>> buckets = new java.util.LinkedHashMap<String, List<JSONObject>>();
        for (String id : groups.keySet()) buckets.put(id, new ArrayList<JSONObject>());
        List<JSONObject> other = new ArrayList<JSONObject>();
        for (int i = 0; i < rows.size(); i++) {
            JSONObject row = rows.get(i);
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

    private static List<Channel> parseM3u(BufferedReader lines) throws Exception {
        List<Channel> channels = new ArrayList<Channel>();
        String name = null;
        String group = "Uncategorized";
        String logo = "";
        boolean header = false;
        String line;
        while ((line = lines.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.startsWith("#EXTM3U") || trimmed.startsWith("#EXTINF")) header = true;
            if (trimmed.startsWith("#EXTINF")) {
                group = quoted(trimmed, "group-title");
                if (group.length() == 0) group = "Uncategorized";
                logo = quoted(trimmed, "tvg-logo");
                int comma = trimmed.lastIndexOf(',');
                name = comma >= 0 ? trimmed.substring(comma + 1).trim() : "Untitled";
                continue;
            }
            if (trimmed.startsWith("#") || name == null) continue;
            String stream = Net.cleanUrl(trimmed);
            if (stream == null) {
                name = null;
                logo = "";
                continue;
            }
            channels.add(new Channel("m3u:" + stream.hashCode(), name, group, stream, channels.size() + 1, logo));
            name = null;
            logo = "";
        }
        if (!header && channels.isEmpty()) throw new Exception("That file is not a channel list");
        return channels;
    }

    private static String quoted(String line, String key) {
        String lower = line.toLowerCase(java.util.Locale.US);
        String token = key.toLowerCase(java.util.Locale.US) + "=\"";
        int at = lower.indexOf(token);
        if (at < 0) return "";
        int start = at + token.length();
        int end = line.indexOf('"', start);
        if (end <= start) return "";
        return line.substring(start, end).trim();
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
        Response response = open(url);
        try {
            okhttp3.ResponseBody body = response.body();
            long total = body.contentLength();
            InputStream in = body.byteStream();
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            long read = 0;
            int n;
            while ((n = in.read(chunk)) >= 0) {
                buf.write(chunk, 0, n);
                read += n;
                if (progress != null) progress.onProgress(read, total);
            }
            return new String(buf.toByteArray(), "UTF-8");
        } finally {
            response.close();
        }
    }

    private static List<JSONObject> readRows(String url) throws Exception {
        Response response = open(url);
        try {
            JsonReader reader = new JsonReader(new InputStreamReader(response.body().byteStream(), "UTF-8"));
            reader.setLenient(true);
            List<JSONObject> rows = new ArrayList<JSONObject>();
            if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                reader.beginArray();
                while (reader.hasNext()) rows.add(readObject(reader));
                reader.endArray();
            }
            reader.close();
            return rows;
        } finally {
            response.close();
        }
    }

    private static List<Channel> readM3u(String url) throws Exception {
        Response response = open(url);
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(response.body().byteStream(), "UTF-8"));
            return parseM3u(reader);
        } finally {
            response.close();
        }
    }

    private static Response open(String url) throws Exception {
        Exception last = null;
        for (int i = 0; i < Net.AGENTS.length; i++) {
            Request request = new Request.Builder().url(url).header("User-Agent", Net.AGENTS[i]).header("Accept", "*/*").build();
            Response response = null;
            try {
                response = Net.client().newCall(request).execute();
                int code = response.code();
                if (code == 401 || code == 403) {
                    last = new Exception("The server refused the connection. Check the address, username, and password.");
                    response.close();
                    continue;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    response.close();
                    throw new Exception("The server responded with " + code);
                }
                return response;
            } catch (Exception error) {
                if (response != null) response.close();
                String message = error.getMessage() == null ? "" : error.getMessage();
                if (message.startsWith("The server")) throw error;
                last = error;
                break;
            }
        }
        if (last != null && last.getMessage() != null) throw last;
        throw new Exception("Could not reach the server");
    }

    private static JSONObject readObject(JsonReader reader) throws Exception {
        JSONObject obj = new JSONObject();
        reader.beginObject();
        while (reader.hasNext()) obj.put(reader.nextName(), readValue(reader));
        reader.endObject();
        return obj;
    }

    private static Object readValue(JsonReader reader) throws Exception {
        JsonToken token = reader.peek();
        if (token == JsonToken.BEGIN_OBJECT) return readObject(reader);
        if (token == JsonToken.BEGIN_ARRAY) {
            JSONArray array = new JSONArray();
            reader.beginArray();
            while (reader.hasNext()) array.put(readValue(reader));
            reader.endArray();
            return array;
        }
        if (token == JsonToken.STRING) return reader.nextString();
        if (token == JsonToken.BOOLEAN) return reader.nextBoolean() ? Boolean.TRUE : Boolean.FALSE;
        if (token == JsonToken.NULL) {
            reader.nextNull();
            return JSONObject.NULL;
        }
        if (token == JsonToken.NUMBER) {
            double number = reader.nextDouble();
            if (number == Math.rint(number) && !Double.isInfinite(number) && Math.abs(number) < 1e15d) {
                return Long.valueOf((long) number);
            }
            return Double.valueOf(number);
        }
        reader.skipValue();
        return JSONObject.NULL;
    }

    private static String enc(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (Exception error) {
            return value;
        }
    }
}
