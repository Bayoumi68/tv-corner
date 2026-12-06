import struct
import zlib
from pathlib import Path

FONT = {
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "V": ["10001", "10001", "10001", "10001", "01010", "01010", "00100"],
    "C": ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
    "N": ["10001", "11001", "10101", "10011", "10001", "10001", "10001"],
    "E": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    " ": ["00000", "00000", "00000", "00000", "00000", "00000", "00000"],
}

BG = (18, 22, 17, 255)
GOLD = (226, 179, 64, 255)
CREAM = (244, 241, 230, 255)
INK = (18, 22, 17, 255)


def png(path, w, h, pixels):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        raw.extend(pixels[y * w : (y + 1) * w])
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    data = b"\x89PNG\r\n\x1a\n"
    data += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    data += chunk(b"IEND", b"")
    Path(path).write_bytes(data)


def blank(w, h, color):
    px = bytearray()
    for _ in range(w * h):
        px.extend(color)
    return px


def set_px(px, w, x, y, color):
    if x < 0 or y < 0 or x >= w:
        return
    i = (y * w + x) * 4
    if i < 0 or i + 4 > len(px):
        return
    px[i : i + 4] = bytes(color)


def rect(px, w, x, y, rw, rh, color):
    for yy in range(y, y + rh):
        for xx in range(x, x + rw):
            set_px(px, w, xx, yy, color)


def text(px, w, phrase, x, y, scale, color):
    cursor = x
    for ch in phrase:
        glyph = FONT.get(ch, FONT[" "])
        for gy, row in enumerate(glyph):
            for gx, bit in enumerate(row):
                if bit == "1":
                    rect(px, w, cursor + gx * scale, y + gy * scale, scale, scale, color)
        cursor += 6 * scale


def icon(size):
    px = blank(size, size, BG)
    m = size // 10
    rect(px, size, m, m, size - 2 * m, size - 2 * m, GOLD)
    inset = m + size // 18
    rect(px, size, inset, inset, size - 2 * inset, size - 2 * inset, BG)
    screen = size // 5
    rect(px, size, screen, screen, size - 2 * screen, size // 2, CREAM)
    text(px, size, "TV", size // 3, size * 3 // 5, max(2, size // 48), GOLD)
    return px


def banner():
    w, h = 320, 180
    px = blank(w, h, BG)
    rect(px, w, 24, 28, 272, 86, GOLD)
    rect(px, w, 32, 36, 256, 70, BG)
    rect(px, w, 48, 48, 160, 46, CREAM)
    text(px, w, "TV", 220, 52, 4, GOLD)
    text(px, w, "CORNER", 78, 128, 4, CREAM)
    return px, w, h


out = Path("/workspace/android-tv/app/src/main/res/drawable")
out.mkdir(parents=True, exist_ok=True)
png(out / "ic_launcher.png", 192, 192, icon(192))
b, bw, bh = banner()
png(out / "tv_banner.png", bw, bh, b)
print("icons ok")
