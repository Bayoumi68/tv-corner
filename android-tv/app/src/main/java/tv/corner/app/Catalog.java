package tv.corner.app;

import android.content.Context;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONObject;

public final class Catalog {
    public static final int CAP = 5000;
    private static final Map<String, String> guides = new HashMap();
    private static Progress progress;
    public final List<Channel> channels;
    public final String source;
    public final String title;
    public final boolean truncated;

    public interface Progress {
        void onProgress(long j, long j2);
    }

    public static void setProgress(Progress callback) {
        progress = callback;
    }

    public static void clearCache(Context context) {
        File[] files = context.getFilesDir().listFiles();
        if (files == null) {
            return;
        }
        for (int i = 0; i < files.length; i++) {
            if (files[i].getName().startsWith("posters-")) {
                files[i].delete();
            }
        }
    }

    public static String guide(Store store, String channelId) {
        if (store == null || channelId == null || !channelId.startsWith("live:") || "m3u".equals(store.kind)) {
            return "";
        }
        String cached = guides.get(channelId);
        if (cached != null) {
            return cached;
        }
        String numeric = channelId.substring("live:".length());
        try {
            String panel = serverBase(store.server);
            HttpUrl url = HttpUrl.parse(panel + "/player_api.php");
            if (url == null) {
                return "";
            }
            String raw = get(url.newBuilder().addQueryParameter("username", store.username).addQueryParameter("password", store.password).addQueryParameter("action", "get_short_epg").addQueryParameter("stream_id", numeric).addQueryParameter("limit", "2").build().toString()).trim();
            JSONArray rows = raw.startsWith("[") ? new JSONArray(raw) : new JSONObject(raw).optJSONArray("epg_listings");
            String now = listing(rows, 0);
            String next = listing(rows, 1);
            String text = now.length() > 0 ? "Now  " + now : "";
            if (next.length() > 0) {
                text = (text.length() == 0 ? new StringBuilder().append("Next  ").append(next) : new StringBuilder().append(text).append("\nNext  ").append(next)).toString();
            }
            if (text.length() == 0) {
                text = "";
            }
            guides.put(channelId, text);
            return text;
        } catch (Exception e) {
            guides.put(channelId, "");
            return "";
        }
    }

    private static String listing(JSONArray rows, int index) {
        JSONObject row;
        if (rows == null || index >= rows.length() || (row = rows.optJSONObject(index)) == null) {
            return "";
        }
        String title = decodeMaybe(row.optString("title", ""));
        String start = row.optString("start", "");
        if (start.length() >= 16) {
            start = start.substring(11, 16);
        }
        if (title.length() == 0) {
            return "";
        }
        return start.length() > 0 ? start + "  " + title : title;
    }

    private static String decodeMaybe(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.length() < 8 || value.indexOf(32) >= 0) {
            return plain(value);
        }
        try {
            byte[] data = Base64.decode(value, 0);
            String text = new String(data, "UTF-8").trim();
            if (text.length() == 0) {
                return plain(value);
            }
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) < '\t') {
                    return plain(value);
                }
            }
            return plain(text);
        } catch (Exception e) {
            return plain(value);
        }
    }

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
        if (!force && cache.isFile() && cache.length() > 2) {
            try {
                return fromCache(readFile(cache), source);
            } catch (Exception e) {
            }
        }
        Catalog fresh = fetchSection(store, section);
        Catalog stamped = new Catalog(fresh.channels, fresh.title, fresh.truncated, source);
        writeFile(cache, toCache(stamped));
        return stamped;
    }

    public static List<Channel> cached(Context context, String section) {
        File cache = new File(context.getFilesDir(), "posters-" + section + ".json");
        if (!cache.isFile() || cache.length() < 3) {
            return new ArrayList();
        }
        try {
            return fromCache(readFile(cache), null).channels;
        } catch (Exception e) {
            return new ArrayList();
        }
    }

    public static List<Channel> seriesEpisodes(Store store, String seriesId) throws Exception {
        JSONArray names;
        String panel;
        JSONObject info;
        HttpUrl url;
        JSONObject body;
        JSONObject episodes;
        Store store2 = store;
        String panel2 = serverBase(store2.server);
        JSONObject info2 = new JSONObject(get(api(panel2, store2.username, store2.password, null)));
        String origin = origin(panel2, info2.optJSONObject("server_info"));
        HttpUrl url2 = HttpUrl.parse(panel2 + "/player_api.php");
        if (url2 == null) {
            throw new Exception("That server address is not valid");
        }
        HttpUrl url3 = url2.newBuilder().addQueryParameter("username", store2.username).addQueryParameter("password", store2.password).addQueryParameter("action", "get_series_info").addQueryParameter("series_id", seriesId).build();
        JSONObject body2 = new JSONObject(get(url3.toString()));
        JSONObject episodes2 = body2.optJSONObject("episodes");
        List<Channel> out = new ArrayList<>();
        if (episodes2 == null || (names = episodes2.names()) == null) {
            return out;
        }
        int i = 0;
        while (i < names.length()) {
            String season = names.optString(i);
            JSONArray rows = episodes2.optJSONArray(season);
            if (rows != null) {
                int j = 0;
                while (j < rows.length()) {
                    JSONObject row = rows.optJSONObject(j);
                    if (row == null) {
                        panel = panel2;
                        info = info2;
                        url = url3;
                        body = body2;
                        episodes = episodes2;
                    } else {
                        panel = panel2;
                        String id = row.optString("id", "");
                        if (id.length() == 0) {
                            info = info2;
                            url = url3;
                            body = body2;
                            episodes = episodes2;
                        } else {
                            info = info2;
                            url = url3;
                            String ext = row.optString("container_extension", "mkv").toLowerCase().replaceAll("[^a-z0-9]", "");
                            if (ext.isEmpty()) {
                                ext = "mkv";
                            }
                            body = body2;
                            String title = row.optString("title", "Episode " + row.optString("episode_num", String.valueOf(j + 1)));
                            episodes = episodes2;
                            String play = origin + "/series/" + enc(store2.username) + "/" + enc(store2.password) + "/" + enc(id) + "." + ext;
                            String image = picture(row, origin);
                            Channel episode = new Channel("episode:" + id, "E" + row.optString("episode_num", String.valueOf(j + 1)) + " · " + title, "Season " + season, play, out.size() + 1, image);
                            readDetails(episode, row);
                            out.add(episode);
                        }
                    }
                    j++;
                    store2 = store;
                    panel2 = panel;
                    info2 = info;
                    url3 = url;
                    body2 = body;
                    episodes2 = episodes;
                }
            }
            i++;
            store2 = store;
            panel2 = panel2;
            info2 = info2;
            url3 = url3;
            body2 = body2;
            episodes2 = episodes2;
        }
        return out;
    }

    public static void fillFacts(Store store, Channel channel) throws Exception {
        if (channel == null || "m3u".equals(store.kind)) {
            return;
        }
        if (channel.plot.length() <= 0 || channel.cast.length() <= 0 || channel.date.length() <= 0) {
            String kind = channel.id.startsWith("vod:") ? "vod" : channel.id.startsWith("series:") ? "series" : "";
            if (kind.length() == 0) {
                return;
            }
            String numeric = channel.id.substring(channel.id.indexOf(58) + 1);
            String panel = serverBase(store.server);
            HttpUrl url = HttpUrl.parse(panel + "/player_api.php");
            if (url == null) {
                return;
            }
            JSONObject body = new JSONObject(get(url.newBuilder().addQueryParameter("username", store.username).addQueryParameter("password", store.password).addQueryParameter("action", "vod".equals(kind) ? "get_vod_info" : "get_series_info").addQueryParameter("vod".equals(kind) ? "vod_id" : "series_id", numeric).build().toString()));
            JSONObject info = body.optJSONObject("info");
            if (info != null) {
                readDetails(channel, info);
            }
            readDetails(channel, body);
        }
    }

    private static Catalog fetchSection(Store store, String section) throws Exception {
        List<Channel> channels;
        if ("m3u".equals(store.kind)) {
            if (!"live".equals(section)) {
                return new Catalog(new ArrayList(), "Playlist", false);
            }
            Catalog main = loadM3u(store.m3u);
            List<Channel> all = new ArrayList<>(main.channels);
            appendPlaylists(store, all);
            return new Catalog(all, main.title, all.size() >= 5000);
        }
        String panel = serverBase(store.server);
        JSONObject info = new JSONObject(get(api(panel, store.username, store.password, null)));
        JSONObject userInfo = info.optJSONObject("user_info");
        if (userInfo == null) {
            throw new Exception("The server did not return login details");
        }
        String status = userInfo.optString("status", "").toLowerCase();
        if ("expired".equals(status)) {
            throw new Exception("The subscription on this server has expired");
        }
        if ("banned".equals(status) || "disabled".equals(status)) {
            throw new Exception("This account is disabled on the server");
        }
        if ("0".equals(String.valueOf(userInfo.opt("auth")))) {
            throw new Exception("The server refused the login. Check the address, username, and password");
        }
        String origin = origin(panel, info.optJSONObject("server_info"));
        List<Channel> channels2 = new ArrayList<>();
        if ("live".equals(section)) {
            Map<String, String> groups = categories(get(api(panel, store.username, store.password, "get_live_categories")));
            addLive(channels2, get(api(panel, store.username, store.password, "get_live_streams")), groups, origin, store.username, store.password);
            channels = channels2;
        } else if ("vod".equals(section)) {
            Map<String, String> groups2 = categories(get(api(panel, store.username, store.password, "get_vod_categories")));
            addVod(channels2, get(api(panel, store.username, store.password, "get_vod_streams")), groups2, origin, store.username, store.password);
            channels = channels2;
        } else {
            Map<String, String> groups3 = categories(get(api(panel, store.username, store.password, "get_series_categories")));
            channels = channels2;
            addSeries(channels, get(api(panel, store.username, store.password, "get_series")), groups3, origin);
        }
        if ("live".equals(section)) {
            appendPlaylists(store, channels);
        }
        if (channels.isEmpty()) {
            throw new Exception("This section is empty");
        }
        String title = "Server";
        HttpUrl panelUrl = HttpUrl.parse(panel);
        if (panelUrl != null && panelUrl.host() != null) {
            title = panelUrl.host();
        }
        return new Catalog(channels, title, channels.size() >= 5000);
    }

    private static void addSeries(List<Channel> out, String json, Map<String, String> groups, String origin) {
        for (JSONObject row : ordered(json, groups)) {
            if (out.size() < 5000 && !row.isNull("series_id")) {
                String id = String.valueOf(row.opt("series_id"));
                Channel channel = new Channel("series:" + id, row.optString("name"), groupName(groups, row, "Series"), "", out.size() + 1, picture(row, origin));
                readDetails(channel, row);
                out.add(channel);
            }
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
                row.put("plot", channel.plot);
                row.put("cast", channel.cast);
                row.put("date", channel.date);
                row.put("rating", channel.rating);
                rows.put(row);
            } catch (Exception e) {
            }
        }
        JSONObject root = new JSONObject();
        try {
            root.put("title", catalog.title);
            root.put("truncated", catalog.truncated);
            root.put("source", catalog.source);
            root.put("channels", rows);
        } catch (Exception e2) {
        }
        return root.toString();
    }

    private static Catalog fromCache(String json, String expected) throws Exception {
        JSONObject root = new JSONObject(json);
        if (expected != null && !expected.equals(root.optString("source"))) {
            throw new Exception("stale cache");
        }
        JSONArray rows = root.optJSONArray("channels");
        List<Channel> channels = new ArrayList<>();
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row != null) {
                    Channel channel = new Channel(row.optString("id"), row.optString("name"), row.optString("group"), row.optString("url"), row.optInt("number"), row.optString("icon"));
                    channel.plot = row.optString("plot", "");
                    channel.cast = row.optString("cast", "");
                    channel.date = row.optString("date", "");
                    channel.rating = row.optString("rating", "");
                    channels.add(channel);
                }
            }
        }
        if (channels.isEmpty()) {
            throw new Exception("empty cache");
        }
        return new Catalog(channels, root.optString("title", "Server"), root.optBoolean("truncated"), root.optString("source", ""));
    }

    private static String sourceKey(Store store) {
        StringBuilder append;
        if (store == null) {
            return "";
        }
        if ("m3u".equals(store.kind)) {
            append = new StringBuilder().append("m3u|").append(store.m3u != null ? store.m3u.trim() : "");
        } else {
            append = new StringBuilder().append("xtream|").append(store.server).append("|").append(store.username);
        }
        String base = append.toString();
        StringBuilder key = new StringBuilder(base);
        for (String path : store.playlists) {
            key.append("||").append(path);
        }
        return key.toString();
    }

    private static void appendPlaylists(Store store, List<Channel> channels) {
        Set<String> used = new HashSet<>();
        Iterator<Channel> it = channels.iterator();
        while (it.hasNext()) {
            used.add(it.next().group);
        }
        for (String path : store.playlists) {
            if (!"m3u".equals(store.kind) || !path.equals(store.m3u)) {
                try {
                    Catalog extra = loadM3u(path);
                    String name = playlistTitle(path);
                    if (used.contains(name)) {
                        name = name + " · playlist";
                    }
                    used.add(name);
                    for (Channel channel : extra.channels) {
                        if (channels.size() >= 5000) {
                            return;
                        }
                        channels.add(new Channel("extra:" + path.hashCode() + ":" + channel.number, channel.name, name, channel.url, channel.number, channel.icon));
                    }
                } catch (Exception e) {
                }
            }
        }
    }

    public static String playlistTitle(String path) {
        String name = new File(path == null ? "" : path).getName();
        int dot = name.lastIndexOf(46);
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name.length() == 0 ? "Playlist" : name;
    }

    private static String readFile(File file) throws Exception {
        int n;
        FileInputStream in = new FileInputStream(file);
        try {
            byte[] data = new byte[(int) file.length()];
            int off = 0;
            while (off < data.length && (n = in.read(data, off, data.length - off)) >= 0) {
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
                out.close();
            } catch (Throwable th) {
                out.close();
                throw th;
            }
        } catch (Exception e) {
        }
    }

    public static Catalog loadXtream(String server, String username, String password) throws Exception {
        String user = username == null ? "" : username.trim();
        String pass = password != null ? password : "";
        if (user.isEmpty() || pass.isEmpty()) {
            throw new Exception("Enter the username and password");
        }
        String panel = serverBase(server);
        try {
            return pullApi(panel, user, pass);
        } catch (Exception first) {
            HttpUrl m3u = HttpUrl.parse(panel + "/get.php");
            if (m3u == null) {
                throw first;
            }
            try {
                return loadM3u(m3u.newBuilder().addQueryParameter("username", user).addQueryParameter("password", pass).addQueryParameter("type", "m3u_plus").addQueryParameter("output", "m3u8").build().toString());
            } catch (Exception e) {
                throw first;
            }
        }
    }

    public static Catalog loadM3u(String raw) throws Exception {
        String text;
        String target = raw == null ? "" : raw.trim();
        if (target.isEmpty()) {
            throw new Exception("Paste the playlist link");
        }
        String title = "Playlist";
        if (target.startsWith("/")) {
            File file = new File(target);
            if (!file.isFile()) {
                throw new Exception("Could not read that playlist");
            }
            if (file.length() > 8000000) {
                throw new Exception("That playlist is too large");
            }
            text = readFile(file);
            title = file.getName();
        } else {
            if (!target.startsWith("http://") && !target.startsWith("https://")) {
                target = "http://" + target;
            }
            text = get(target);
            HttpUrl url = HttpUrl.parse(target);
            if (url != null && url.host() != null) {
                title = url.host();
            }
        }
        if (!text.contains("#EXTM3U") && !text.contains("#EXTINF")) {
            throw new Exception("That file is not a channel list");
        }
        List<Channel> channels = parseM3u(text);
        if (channels.isEmpty()) {
            throw new Exception("The playlist is empty");
        }
        return new Catalog(channels, title, channels.size() >= 5000);
    }

    private static Catalog pullApi(String panel, String user, String pass) throws Exception {
        JSONObject info = new JSONObject(get(api(panel, user, pass, null)));
        JSONObject userInfo = info.optJSONObject("user_info");
        if (userInfo == null) {
            throw new Exception("The server did not return login details");
        }
        String status = userInfo.optString("status", "").toLowerCase();
        if ("expired".equals(status)) {
            throw new Exception("The subscription on this server has expired");
        }
        if ("banned".equals(status) || "disabled".equals(status)) {
            throw new Exception("This account is disabled on the server");
        }
        if ("0".equals(String.valueOf(userInfo.opt("auth")))) {
            throw new Exception("The server refused the login. Check the address, username, and password");
        }
        String origin = origin(panel, info.optJSONObject("server_info"));
        Map<String, String> liveMap = categories(get(api(panel, user, pass, "get_live_categories")));
        Map<String, String> vodMap = categories(get(api(panel, user, pass, "get_vod_categories")));
        List<Channel> channels = new ArrayList<>();
        addLive(channels, get(api(panel, user, pass, "get_live_streams")), liveMap, origin, user, pass);
        addVod(channels, get(api(panel, user, pass, "get_vod_streams")), vodMap, origin, user, pass);
        if (channels.isEmpty()) {
            throw new Exception("The server returned no channels");
        }
        String title = "Server";
        HttpUrl panelUrl = HttpUrl.parse(panel);
        if (panelUrl != null && panelUrl.host() != null) {
            title = panelUrl.host();
        }
        return new Catalog(channels, title, channels.size() >= 5000);
    }

    private static void addLive(List<Channel> out, String json, Map<String, String> groups, String origin, String user, String pass) {
        for (JSONObject row : ordered(json, groups)) {
            if (out.size() >= 5000) {
                return;
            }
            String id = String.valueOf(row.opt("stream_id"));
            String group = groupName(groups, row, "Uncategorized");
            int number = row.has("num") ? row.optInt("num", out.size() + 1) : out.size() + 1;
            String url = origin + "/live/" + enc(user) + "/" + enc(pass) + "/" + enc(id) + ".m3u8";
            Channel channel = new Channel("live:" + id, row.optString("name"), group, url, number, picture(row, origin));
            readDetails(channel, row);
            out.add(channel);
        }
    }

    private static void addVod(List<Channel> out, String json, Map<String, String> groups, String origin, String user, String pass) {
        for (JSONObject row : ordered(json, groups)) {
            if (out.size() >= 5000) {
                return;
            }
            String id = String.valueOf(row.opt("stream_id"));
            String ext = row.optString("container_extension", "mp4").toLowerCase().replaceAll("[^a-z0-9]", "");
            if (ext.isEmpty()) {
                ext = "mp4";
            }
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
        if (raw.length() == 0 && info != null) {
            raw = first(info, "movie_image", "cover_big", "cover", "stream_icon");
        }
        String raw2 = raw.trim().replace("\\/", "/");
        if (raw2.length() == 0 || "null".equalsIgnoreCase(raw2)) {
            return "";
        }
        if (raw2.startsWith("http://") || raw2.startsWith("https://")) {
            return raw2;
        }
        if (raw2.startsWith("//")) {
            return "http:" + raw2;
        }
        if (origin == null || origin.length() == 0) {
            return "";
        }
        if (!raw2.startsWith("/")) {
            raw2 = "/" + raw2;
        }
        return origin + raw2;
    }

    private static void readDetails(Channel channel, JSONObject row) {
        if (channel == null || row == null) {
            return;
        }
        JSONObject info = row.optJSONObject("info");
        String plot = pick(row, "plot", "description", "plot_outline");
        if (plot.length() == 0 && info != null) {
            plot = pick(info, "plot", "description", "plot_outline");
        }
        if (plot.length() > 0) {
            channel.plot = clip(plain(plot));
        }
        String cast = pick(row, "cast", "actors", "actor");
        if (cast.length() == 0 && info != null) {
            cast = pick(info, "cast", "actors", "actor");
        }
        if (cast.length() > 0) {
            channel.cast = clip(plain(cast));
        }
        String date = pick(row, "releasedate", "release_date", "releaseDate", "year", "date");
        if (date.length() == 0 && info != null) {
            date = pick(info, "releasedate", "release_date", "releaseDate", "year", "date");
        }
        if (date.length() > 10 && date.charAt(10) == ' ') {
            date = date.substring(0, 10);
        }
        if (date.length() > 0 && !"0".equals(date)) {
            channel.date = date;
        }
        String rating = pick(row, "rating", "rating_5based");
        if (rating.length() == 0 && info != null) {
            rating = pick(info, "rating", "rating_5based");
        }
        if ("0".equals(rating) || "0.0".equals(rating) || "0.00".equals(rating)) {
            rating = "";
        }
        if ("n/a".equalsIgnoreCase(rating)) {
            rating = "";
        }
        if (rating.length() > 0) {
            channel.rating = rating;
        }
    }

    private static String pick(JSONObject row, String... keys) {
        for (String key : keys) {
            Object raw = row.opt(key);
            if (raw instanceof JSONArray) {
                JSONArray array = (JSONArray) raw;
                StringBuilder joined = new StringBuilder();
                for (int i = 0; i < array.length(); i++) {
                    String item = array.optString(i, "").trim();
                    if (item.length() != 0 && !"null".equalsIgnoreCase(item)) {
                        if (joined.length() > 0) {
                            joined.append(", ");
                        }
                        joined.append(item);
                    }
                }
                if (joined.length() > 0) {
                    return joined.toString();
                }
            } else {
                String value = row.optString(key, "").trim();
                if (value.length() > 0 && !"null".equalsIgnoreCase(value) && !"n/a".equalsIgnoreCase(value)) {
                    return value;
                }
            }
        }
        return "";
    }

    private static String plain(String value) {
        return value.replaceAll("<[^>]+>", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
    }

    private static String clip(String value) {
        return value.length() > 900 ? value.substring(0, 900).trim() : value;
    }

    private static String first(JSONObject row, String... keys) {
        for (String key : keys) {
            String value = row.optString(key, "").trim();
            if (value.length() > 0 && !"null".equalsIgnoreCase(value)) {
                return value;
            }
        }
        return "";
    }

    private static String groupName(Map<String, String> groups, JSONObject row, String fallback) {
        String key = String.valueOf(row.opt("category_id"));
        return groups.containsKey(key) ? groups.get(key) : fallback;
    }

    private static List<JSONObject> ordered(String json, Map<String, String> groups) {
        JSONArray rows = array(json);
        Map<String, List<JSONObject>> buckets = new LinkedHashMap<>();
        for (String id : groups.keySet()) {
            buckets.put(id, new ArrayList<>());
        }
        ArrayList arrayList = new ArrayList();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row != null && (!row.isNull("stream_id") || !row.isNull("series_id"))) {
                String cat = String.valueOf(row.opt("category_id"));
                List<JSONObject> bucket = buckets.get(cat);
                if (bucket == null) {
                    arrayList.add(row);
                } else {
                    bucket.add(row);
                }
            }
        }
        List<JSONObject> out = new ArrayList<>();
        Iterator<List<JSONObject>> it = buckets.values().iterator();
        while (it.hasNext()) {
            out.addAll(it.next());
        }
        out.addAll(arrayList);
        return out;
    }

    private static Map<String, String> categories(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        JSONArray rows = array(json);
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row != null && !row.isNull("category_id")) {
                String name = row.optString("category_name", "").trim();
                map.put(String.valueOf(row.opt("category_id")), name.isEmpty() ? "Uncategorized" : name);
            }
        }
        return map;
    }

    private static JSONArray array(String json) {
        try {
            String trimmed = json.trim();
            if (trimmed.startsWith("[")) {
                return new JSONArray(trimmed);
            }
        } catch (Exception e) {
        }
        return new JSONArray();
    }

    private static String origin(String panel, JSONObject info) {
        if (info == null) {
            return panel;
        }
        String host = info.optString("url", "");
        String protocol = "https".equals(info.optString("server_protocol")) ? "https" : "http";
        String port = "https".equals(protocol) ? info.optString("https_port", info.optString("port", "")) : info.optString("port", "");
        return (host.isEmpty() || port.isEmpty() || "0".equals(port)) ? panel : protocol + "://" + host + ":" + port;
    }

    private static String api(String panel, String user, String pass, String action) {
        HttpUrl base = HttpUrl.parse(panel + "/player_api.php");
        if (base == null) {
            return panel;
        }
        HttpUrl.Builder b = base.newBuilder().addQueryParameter("username", user).addQueryParameter("password", pass);
        if (action != null) {
            b.addQueryParameter("action", action);
        }
        return b.build().toString();
    }

    private static List<Channel> parseM3u(String text) {
        String[] lines;
        String[] lines2 = text.split("\\r?\\n");
        List<Channel> channels = new ArrayList<>();
        String name = null;
        String group = "Uncategorized";
        String logo = "";
        int length = lines2.length;
        int i = 0;
        while (i < length) {
            String line = lines2[i];
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                lines = lines2;
            } else if (trimmed.startsWith("#EXTINF")) {
                String logo2 = quoted(trimmed, "group-title");
                group = logo2.length() > 0 ? logo2 : "Uncategorized";
                logo = quoted(trimmed, "tvg-logo");
                int comma = trimmed.lastIndexOf(44);
                name = comma >= 0 ? trimmed.substring(comma + 1).trim() : "Untitled";
                lines = lines2;
            } else if (trimmed.startsWith("#")) {
                lines = lines2;
            } else if (name == null) {
                lines = lines2;
            } else {
                String stream = Net.cleanUrl(trimmed);
                if (stream == null) {
                    name = null;
                    logo = "";
                    lines = lines2;
                } else {
                    lines = lines2;
                    channels.add(new Channel("m3u:" + stream.hashCode(), name, group, stream, channels.size() + 1, logo));
                    name = null;
                    logo = "";
                    if (channels.size() >= 5000) {
                        break;
                    }
                }
            }
            i++;
            lines2 = lines;
        }
        return channels;
    }

    private static String quoted(String line, String key) {
        int start;
        int end;
        String lower = line.toLowerCase(Locale.US);
        String token = key.toLowerCase(Locale.US) + "=\"";
        int at = lower.indexOf(token);
        if (at < 0 || (end = line.indexOf(34, (start = token.length() + at))) <= start) {
            return "";
        }
        return line.substring(start, end).trim();
    }

    private static String serverBase(String input) throws Exception {
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            throw new Exception("Enter the server address");
        }
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "http://" + trimmed;
        }
        HttpUrl url = HttpUrl.parse(trimmed);
        if (url != null && url.host() != null) {
            String path = url.encodedPath().replaceAll("/(player_api|get|xmltv)\\.php$", "");
            if (path.endsWith("/")) {
                path = path.substring(0, path.length() - 1);
            }
            return url.scheme() + "://" + url.host() + (url.port() != HttpUrl.defaultPort(url.scheme()) ? ":" + url.port() : "") + path;
        }
        throw new Exception("That server address is not valid");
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
                ResponseBody body = response.body();
                long total = body.contentLength();
                InputStream in = body.byteStream();
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                long read = 0;
                int n;
                while ((n = in.read(chunk)) >= 0) {
                    if (read + n > 8000000) {
                        throw new Exception("The server response is too large");
                    }
                    buf.write(chunk, 0, n);
                    read += n;
                    if (progress != null) {
                        progress.onProgress(read, total);
                    }
                }
                return new String(buf.toByteArray(), "UTF-8");
            } catch (Exception error) {
                String message = error.getMessage() == null ? "" : error.getMessage();
                if (message.startsWith("The server")) {
                    throw error;
                }
                last = error;
            } finally {
                if (response != null) {
                    response.close();
                }
            }
        }
        if (last != null && last.getMessage() != null) {
            throw last;
        }
        throw new Exception("Could not reach the server");
    }

    private static String enc(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return value;
        }
    }
}
