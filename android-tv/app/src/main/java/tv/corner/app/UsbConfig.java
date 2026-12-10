package tv.corner.app;

import android.os.Environment;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class UsbConfig {
    private UsbConfig() {
    }

    public static List<File> roots() {
        List<File> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        addRoot(out, seen, Environment.getExternalStorageDirectory());
        addRoot(out, seen, new File("/sdcard"));
        addRoot(out, seen, new File("/storage/emulated/0"));
        addRoot(out, seen, new File("/mnt/sdcard"));
        addChildren(out, seen, new File("/storage"));
        addChildren(out, seen, new File("/mnt"));
        addChildren(out, seen, new File("/mnt/media_rw"));
        addChildren(out, seen, new File("/mnt/usb_storage"));
        addChildren(out, seen, new File("/storage/usbotg"));
        addChildren(out, seen, new File("/usb"));
        BufferedReader reader = null;
        try {
            try {
                reader = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/mounts"), "UTF-8"));
                while (true) {
                    String line = reader.readLine();
                    if (line == null) {
                        break;
                    }
                    String[] parts = line.split(" ");
                    if (parts.length >= 2) {
                        String point = parts[1].replace("\\040", " ");
                        if (point.startsWith("/mnt") || point.startsWith("/storage") || point.startsWith("/usb") || point.startsWith("/sdcard")) {
                            addRoot(out, seen, new File(point));
                        }
                    }
                }
                reader.close();
            } catch (Exception e) {
                if (reader != null) {
                    reader.close();
                }
            } catch (Throwable th) {
                if (reader != null) {
                    try {
                        reader.close();
                    } catch (Exception e2) {
                    }
                }
                throw th;
            }
        } catch (Exception e3) {
        }
        return out;
    }

    private static void addChildren(List<File> out, Set<String> seen, File dir) {
        File[] kids = listFiles(dir);
        if (kids == null) {
            return;
        }
        for (File kid : kids) {
            addRoot(out, seen, kid);
        }
    }

    public static File[] listFiles(final File dir) {
        if (dir == null) {
            return null;
        }
        final File[][] found = new File[1][];
        final boolean[] done = new boolean[1];
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                File[] rows = null;
                try {
                    rows = dir.listFiles();
                } catch (Exception e) {
                }
                synchronized (found) {
                    found[0] = rows;
                    done[0] = true;
                    found.notifyAll();
                }
            }
        });
        worker.setDaemon(true);
        worker.start();
        synchronized (found) {
            long end = System.currentTimeMillis() + 2000;
            while (!done[0]) {
                long wait = end - System.currentTimeMillis();
                if (wait <= 0) {
                    break;
                }
                try {
                    found.wait(wait);
                } catch (InterruptedException e) {
                }
            }
        }
        if (!done[0]) {
            return null;
        }
        return found[0];
    }

    private static void addRoot(List<File> out, Set<String> seen, File file) {
        String key;
        if (file == null || !file.isDirectory()) {
            return;
        }
        String name = file.getName();
        if ("self".equals(name) || "legacy".equals(name)) {
            return;
        }
        try {
            key = file.getCanonicalPath();
        } catch (Exception e) {
            key = file.getAbsolutePath();
        }
        if (seen.add(key)) {
            out.add(file);
        }
    }

    public static File find() {
        Set<File> roots = new LinkedHashSet<>();
        File primary = Environment.getExternalStorageDirectory();
        if (primary != null) {
            roots.add(primary);
        }
        addMounts(roots);
        roots.add(new File("/storage"));
        roots.add(new File("/mnt"));
        roots.add(new File("/usb"));
        roots.add(new File("/mnt/usb_storage"));
        roots.add(new File("/mnt/usbhost"));
        roots.add(new File("/storage/usbotg"));
        for (File root : roots) {
            File hit = search(root, 0);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    public static String read(File file) throws Exception {
        StringBuilder out = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
        try {
            char[] buf = new char[2048];
            do {
                int n = reader.read(buf);
                if (n < 0) {
                    break;
                }
                out.append(buf, 0, n);
            } while (out.length() <= 64000);
            reader.close();
            return out.toString();
        } catch (Throwable th) {
            reader.close();
            throw th;
        }
    }

    public static void apply(Store store, String text) throws Exception {
        String body;
        String[] strArr;
        String body2 = text.startsWith("\ufeff") ? text.substring(1) : text;
        List<String> plain = new ArrayList<>();
        String server = null;
        String user = null;
        String pass = null;
        String m3u = null;
        boolean keyed = false;
        String[] split = body2.split("\\r?\\n");
        int length = split.length;
        int i = 0;
        while (i < length) {
            String raw = split[i];
            String line = raw.trim();
            if (line.isEmpty()) {
                body = body2;
                strArr = split;
            } else if (line.startsWith("#")) {
                body = body2;
                strArr = split;
            } else {
                int eq = line.indexOf(61);
                if (eq <= 0) {
                    body = body2;
                    strArr = split;
                } else {
                    body = body2;
                    String key = line.substring(0, eq).trim().toLowerCase(Locale.US);
                    String value = line.substring(eq + 1).trim();
                    strArr = split;
                    if ("server".equals(key) || "host".equals(key) || "url".equals(key) || "سيرفر".equals(key) || "السيرفر".equals(key)) {
                        server = value;
                        keyed = true;
                    } else if ("username".equals(key) || "user".equals(key) || "مستخدم".equals(key) || "المستخدم".equals(key)) {
                        user = value;
                        keyed = true;
                    } else if ("password".equals(key) || "pass".equals(key) || "باسورد".equals(key) || "كلمة المرور".equals(key)) {
                        pass = value;
                        keyed = true;
                    } else if ("m3u".equals(key) || "playlist".equals(key)) {
                        m3u = value;
                        keyed = true;
                    }
                }
                plain.add(line);
            }
            i++;
            body2 = body;
            split = strArr;
        }
        if (m3u != null && m3u.length() > 0) {
            store.kind = "m3u";
            store.m3u = m3u;
            return;
        }
        if (keyed && server != null && user != null && pass != null) {
            store.kind = "xtream";
            store.server = server;
            store.username = user;
            store.password = pass;
            return;
        }
        if (plain.size() == 1 && plain.get(0).startsWith("http")) {
            store.kind = "m3u";
            store.m3u = plain.get(0);
        } else {
            if (plain.size() >= 3) {
                store.kind = "xtream";
                store.server = plain.get(0);
                store.username = plain.get(1);
                store.password = plain.get(2);
                return;
            }
            throw new Exception("tvcorner.txt needs 3 lines: server, username, password.");
        }
    }

    private static void addMounts(Set<File> roots) {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/mounts"), "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(" ");
                if (parts.length < 3) {
                    continue;
                }
                String point = parts[1].replace("\\040", " ");
                String fs = parts[2];
                if (!isStorageFs(fs)) {
                    continue;
                }
                if (point.startsWith("/mnt") || point.startsWith("/storage") || point.startsWith("/usb")) {
                    roots.add(new File(point));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static boolean isStorageFs(String fs) {
        return "vfat".equals(fs) || "exfat".equals(fs) || "ntfs".equals(fs) || "fuse".equals(fs) || "fuseblk".equals(fs) || "sdcardfs".equals(fs) || "ext4".equals(fs);
    }

    private static File search(File dir, int depth) {
        File[] kids;
        File hit;
        if (dir == null || !dir.isDirectory() || depth > 2 || (kids = dir.listFiles()) == null) {
            return null;
        }
        for (File kid : kids) {
            if (kid.isFile() && isConfigName(kid.getName())) {
                return kid;
            }
        }
        if (depth == 2) {
            return null;
        }
        for (File kid2 : kids) {
            if (kid2.isDirectory()) {
                String name = kid2.getName().toLowerCase(Locale.US);
                if (!name.startsWith(".") && !"android".equals(name) && !"lost.dir".equals(name) && (hit = search(kid2, depth + 1)) != null) {
                    return hit;
                }
            }
        }
        return null;
    }

    private static boolean isConfigName(String name) {
        String lower = name.toLowerCase(Locale.US);
        return "tvcorner.txt".equals(lower) || "tv-corner.txt".equals(lower) || "server.txt".equals(lower);
    }
}
