#!/usr/bin/env python3
"""Drive TV Corner on an emulator and save README screenshots.

Content is a local sample only: fake names, colored logos, and a short
generated clip. Nothing here is a real IPTV account or a real stream.
"""

import os
import struct
import subprocess
import threading
import time
import zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from xml.etree import ElementTree

OUT = os.environ.get("SHOT_DIR", "docs/screenshots")
HOST = "10.0.2.2"
PORT = 8765
PKG = "tv.corner.app"
os.makedirs(OUT, exist_ok=True)


def png(path, rgb):
    width, height = 80, 80
    row = b"\x00" + bytes(rgb) * width
    raw = row * height
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    blob = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b"")
    with open(path, "wb") as handle:
        handle.write(blob)


def adb(*args, check=True):
    result = subprocess.run(["adb", *args], stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    text = result.stdout.decode("utf-8", "replace")
    if check and result.returncode != 0:
        raise RuntimeError("adb %s failed: %s" % (" ".join(args), text[-500:]))
    return text


def key(name, pause=0.45):
    adb("shell", "input", "keyevent", name)
    time.sleep(pause)


def ui_root():
    adb("shell", "uiautomator", "dump", "/sdcard/uidump.xml", check=False)
    xml = adb("exec-out", "cat", "/sdcard/uidump.xml", check=False)
    start = xml.find("<")
    if start < 0:
        return None
    try:
        return ElementTree.fromstring(xml[start:])
    except ElementTree.ParseError:
        return None


def nodes(root):
    if root is None:
        return []
    return list(root.iter("node"))


def focused(root):
    for node in nodes(root):
        if node.attrib.get("focused") == "true":
            return node
    return None


def label(node):
    if node is None:
        return ""
    return node.attrib.get("text") or node.attrib.get("content-desc") or ""


def screen_text(root):
    parts = []
    for node in nodes(root):
        text = node.attrib.get("text") or ""
        if text:
            parts.append(text)
    return "\n".join(parts)


def wait_for(fragment, timeout=25):
    end = time.time() + timeout
    last = ""
    while time.time() < end:
        root = ui_root()
        last = screen_text(root)
        if fragment in last:
            return root
        time.sleep(0.6)
    raise RuntimeError("timed out waiting for %r. Saw:\n%s" % (fragment, last[-800:]))


def shot(name):
    time.sleep(0.8)
    raw = subprocess.check_output(["adb", "exec-out", "screencap", "-p"])
    path = os.path.join(OUT, name + ".png")
    with open(path, "wb") as handle:
        handle.write(raw)
    root = ui_root()
    if root is not None:
        ElementTree.ElementTree(root).write(os.path.join(OUT, name + ".xml"))
    print("saved", path, len(raw))
    return path


def focus_until(fragment, keys, limit=14):
    for _ in range(limit):
        root = ui_root()
        current = label(focused(root))
        if fragment in current or fragment in screen_text(root) and fragment in current:
            return True
        if fragment in current:
            return True
        key(keys[0] if isinstance(keys, str) else keys[_ % len(keys)])
    root = ui_root()
    return fragment in label(focused(root))


def move_to(fragment, directions):
    for direction in directions:
        root = ui_root()
        if fragment in label(focused(root)):
            return True
        key(direction)
    return fragment in label(focused(ui_root()))


class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        print("http", fmt % args)

    def _send(self, body, ctype):
        data = body if isinstance(body, bytes) else body.encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        path = self.path.split("?", 1)[0]
        if path.endswith(".png"):
            name = path.rsplit("/", 1)[-1]
            file_path = os.path.join("/tmp/sample-logos", name)
            if os.path.isfile(file_path):
                with open(file_path, "rb") as handle:
                    self._send(handle.read(), "image/png")
                return
        if path.endswith("sample.m3u"):
            self._send(M3U, "application/vnd.apple.mpegurl")
            return
        if path.endswith(".mp4") or path.endswith(".m3u8") or path.endswith(".ts"):
            clip = "/tmp/sample-clip.mp4"
            if os.path.isfile(clip):
                with open(clip, "rb") as handle:
                    self._send(handle.read(), "video/mp4")
                return
        if "player_api.php" in self.path or path.endswith("player_api.php"):
            self._send(api_body(self.path), "application/json")
            return
        self.send_response(404)
        self.end_headers()


def api_body(url):
    if "get_series_info" in url:
        return SERIES_INFO
    if "get_vod_info" in url:
        return VOD_INFO
    if "get_live_categories" in url:
        return LIVE_CATS
    if "get_live_streams" in url:
        return LIVE_STREAMS
    if "get_vod_categories" in url:
        return VOD_CATS
    if "get_vod_streams" in url:
        return VOD_STREAMS
    if "get_series_categories" in url:
        return SERIES_CATS
    if "get_series" in url:
        return SERIES
    return AUTH


BASE = "http://%s:%d" % (HOST, PORT)
M3U = """#EXTM3U
#EXTINF:-1 tvg-logo="%s/news.png" group-title="Sample News",Sample News One
%s/clip.mp4
#EXTINF:-1 tvg-logo="%s/news.png" group-title="Sample News",Sample News Two
%s/clip.mp4
#EXTINF:-1 tvg-logo="%s/sport.png" group-title="Sample Sport",Sample Sport One
%s/clip.mp4
#EXTINF:-1 tvg-logo="%s/kids.png" group-title="Sample Kids",Sample Kids Hour
%s/clip.mp4
""" % (BASE, BASE, BASE, BASE, BASE, BASE, BASE, BASE)

AUTH = """{"user_info":{"auth":1,"status":"Active","username":"demo"},"server_info":{"url":"%s","port":"%d","server_protocol":"http"}}""" % (HOST, PORT)
LIVE_CATS = """[{"category_id":"1","category_name":"Sample News"},{"category_id":"2","category_name":"Sample Sport"}]"""
LIVE_STREAMS = """[
 {"num":1,"name":"Sample News One","stream_id":101,"stream_icon":"%s/news.png","category_id":"1"},
 {"num":2,"name":"Sample News Two","stream_id":102,"stream_icon":"%s/news.png","category_id":"1"},
 {"num":3,"name":"Sample Sport One","stream_id":201,"stream_icon":"%s/sport.png","category_id":"2"}
]""" % (BASE, BASE, BASE)
VOD_CATS = """[{"category_id":"9","category_name":"Sample Films"}]"""
VOD_STREAMS = """[
 {"num":1,"name":"Sample Movie: The Picnic","stream_id":301,"stream_icon":"%s/movie.png","category_id":"9","container_extension":"mp4","plot":"A made-up picnic movie used only for screenshots.","cast":"Alex Sample, Rio Example","year":"2020","rating":"7.2"}
]""" % BASE
SERIES_CATS = """[{"category_id":"8","category_name":"Sample Shows"}]"""
SERIES = """[
 {"name":"Sample Series: Harbor Street","series_id":401,"cover":"%s/series.png","category_id":"8","plot":"A made-up series about a quiet street.","cast":"Sam Example","year":"2021","rating":"8.1"}
]""" % BASE
SERIES_INFO = """{"info":{"plot":"A made-up series about a quiet street.","cast":"Sam Example","year":"2021","rating":"8.1","cover":"%s/series.png"},"episodes":{"1":[{"id":"501","title":"The First Lamp","episode_num":"1","container_extension":"mp4","season":"1"},{"id":"502","title":"The Second Lamp","episode_num":"2","container_extension":"mp4","season":"1"}],"2":[{"id":"503","title":"Winter Window","episode_num":"1","container_extension":"mp4","season":"2"}]}}""" % BASE
VOD_INFO = """{"info":{"plot":"A made-up picnic movie used only for screenshots.","cast":"Alex Sample, Rio Example","year":"2020","rating":"7.2","movie_image":"%s/movie.png"}}""" % BASE


def serve():
    os.makedirs("/tmp/sample-logos", exist_ok=True)
    png("/tmp/sample-logos/news.png", (70, 120, 180))
    png("/tmp/sample-logos/sport.png", (40, 140, 90))
    png("/tmp/sample-logos/kids.png", (190, 140, 50))
    png("/tmp/sample-logos/movie.png", (150, 70, 90))
    png("/tmp/sample-logos/series.png", (90, 80, 160))
    with open("/tmp/sample.m3u", "w", encoding="utf-8") as handle:
        handle.write(M3U)
    httpd = ThreadingHTTPServer(("0.0.0.0", PORT), Handler)
    thread = threading.Thread(target=httpd.serve_forever, daemon=True)
    thread.start()
    return httpd


def make_clip():
    if os.path.isfile("/tmp/sample-clip.mp4"):
        return
    subprocess.run(
        ["ffmpeg", "-y", "-f", "lavfi", "-i", "color=c=0x1c3348:s=640x360:d=4",
         "-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo", "-shortest",
         "-c:v", "mpeg4", "-c:a", "aac", "/tmp/sample-clip.mp4"],
        check=False,
    )


def launch():
    adb("shell", "am", "force-stop", PKG)
    time.sleep(0.4)
    adb("shell", "am", "start", "-n", PKG + "/.MainActivity")


def ok():
    key("KEYCODE_DPAD_CENTER", 0.7)


def seek_focus(fragment, directions, limit=16):
    for i in range(limit):
        root = ui_root()
        if fragment in label(focused(root)):
            return True
        key(directions[i % len(directions)])
    return fragment in label(focused(ui_root()))


def main():
    make_clip()
    serve()
    adb("shell", "settings", "put", "global", "window_animation_scale", "0", check=False)
    adb("shell", "settings", "put", "global", "transition_animation_scale", "0", check=False)
    adb("shell", "settings", "put", "global", "animator_duration_scale", "0", check=False)
    adb("install", "-r", "-t", "android-tv/app/build/outputs/apk/debug/app-debug.apk")
    adb("shell", "pm", "grant", PKG, "android.permission.READ_EXTERNAL_STORAGE", check=False)
    adb("push", "/tmp/sample.m3u", "/sdcard/sample.m3u")
    launch()
    wait_for("Open playlist")
    shot("01-connect")

    # File picker, then back. The sample list itself is loaded from the local URL.
    seek_focus("Choose M3U file", ["KEYCODE_DPAD_UP"])
    ok()
    time.sleep(1.2)
    shot("02-file-picker")
    key("KEYCODE_BACK", 0.6)
    wait_for("Open playlist")

    seek_focus("http://", ["KEYCODE_DPAD_DOWN"])
    # Clear any hint focus and type the local playlist. Characters that
    # `input text` cannot send are percent-escaped the way adb expects.
    typed = (
        "http\\://10.0.2.2\\:8765/sample.m3u"
    )
    adb("shell", "input", "text", typed)
    time.sleep(0.4)
    seek_focus("Open playlist", ["KEYCODE_DPAD_DOWN"])
    ok()
    try:
        wait_for("Live TV", 20)
    except RuntimeError:
        print("URL entry did not open home; writing the sample account and restarting")
        write_prefs("m3u", m3u=BASE + "/sample.m3u")
        launch()
        wait_for("Live TV", 20)
    shot("03-home")

    # Live TV is the focused tile.
    ok()
    wait_for("Sample News", 30)
    shot("04-live-groups")
    seek_focus("Sample News", ["KEYCODE_DPAD_DOWN", "KEYCODE_DPAD_UP"])
    ok()
    time.sleep(0.8)
    shot("05-live-channels")

    # Search keyboard sits on the section toolbar.
    key("KEYCODE_BACK", 0.5)
    # Move toward the toolbar Search button: left/up from the list.
    seek_focus("Search", ["KEYCODE_DPAD_UP", "KEYCODE_DPAD_LEFT", "KEYCODE_DPAD_RIGHT"])
    if "Search" in label(focused(ui_root())):
        ok()
        time.sleep(0.6)
    shot("06-search-keyboard")
    key("KEYCODE_BACK", 0.4)

    # Favorite the focused title, then open Favorites from home.
    seek_focus("Sample", ["KEYCODE_DPAD_RIGHT", "KEYCODE_DPAD_DOWN"])
    adb("shell", "input", "keyevent", "--longpress", "KEYCODE_DPAD_CENTER", check=False)
    time.sleep(0.8)
    key("KEYCODE_BACK", 0.5)
    key("KEYCODE_BACK", 0.5)
    wait_for("Favorites", 15)
    seek_focus("Favorites", ["KEYCODE_DPAD_DOWN", "KEYCODE_DPAD_RIGHT"])
    ok()
    time.sleep(1.5)
    shot("07-favorites")
    key("KEYCODE_BACK", 0.5)

    # Movies and series need the Xtream-shaped local sample. An M3U login
    # only fills Live TV.
    write_prefs("xtream", server="%s:%d" % (HOST, PORT), username="demo", password="demo")
    launch()
    wait_for("Movies", 15)
    seek_focus("Movies", ["KEYCODE_DPAD_RIGHT", "KEYCODE_DPAD_DOWN"])
    ok()
    wait_for("Sample Movie", 30)
    shot("08-movies")
    seek_focus("Sample Films", ["KEYCODE_DPAD_DOWN"])
    ok()
    time.sleep(0.8)
    shot("09-movie-details")
    key("KEYCODE_BACK", 0.4)
    key("KEYCODE_BACK", 0.5)
    wait_for("Series", 12)
    seek_focus("Series", ["KEYCODE_DPAD_DOWN", "KEYCODE_DPAD_LEFT", "KEYCODE_DPAD_RIGHT"])
    ok()
    wait_for("Harbor", 30)
    shot("10-series")
    seek_focus("Sample Shows", ["KEYCODE_DPAD_DOWN"])
    ok()
    time.sleep(0.6)
    seek_focus("Harbor", ["KEYCODE_DPAD_RIGHT", "KEYCODE_DPAD_DOWN"])
    ok()
    time.sleep(1.2)
    shot("11-seasons")

    # Player from a season episode, or from live if that did not open.
    seek_focus("First Lamp", ["KEYCODE_DPAD_RIGHT", "KEYCODE_DPAD_DOWN"])
    if "Lamp" in label(focused(ui_root())) or "Season" in screen_text(ui_root()):
        # Open the season, then the episode.
        if "Season" in label(focused(ui_root())):
            ok()
            time.sleep(0.8)
            shot("11-seasons")
            seek_focus("Lamp", ["KEYCODE_DPAD_RIGHT", "KEYCODE_DPAD_DOWN"])
        ok()
    time.sleep(3.5)
    shot("12-player")
    print("done")


def write_prefs(kind, server="", username="", password="", m3u=""):
    xml = """<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
<string name="kind">%s</string>
<string name="server">%s</string>
<string name="username">%s</string>
<string name="password">%s</string>
<string name="m3u">%s</string>
<string name="playlists">[]</string>
</map>
""" % (kind, server, username, password, m3u)
    local = "/tmp/tvcorner.xml"
    with open(local, "w", encoding="utf-8") as handle:
        handle.write(xml)
    adb("shell", "am", "force-stop", PKG)
    adb("push", local, "/data/local/tmp/tvcorner.xml")
    adb("shell", "run-as", PKG, "mkdir", "-p", "shared_prefs")
    adb("shell", "run-as", PKG, "cp", "/data/local/tmp/tvcorner.xml", "shared_prefs/tvcorner.xml")


if __name__ == "__main__":
    main()
