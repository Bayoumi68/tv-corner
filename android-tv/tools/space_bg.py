import math, random, struct, zlib

def png(path, w, h, pixels):
    raw = b"".join(b"\x00" + bytes(pixels[y * w * 3:(y + 1) * w * 3]) for y in range(h))
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    open(path, "wb").write(data)

w, h = 1280, 720
rng = random.Random(11)
pix = bytearray(w * h * 3)
for y in range(h):
    for x in range(w):
        nx = (x - w * 0.5) / w
        ny = (y - h * 0.42) / h
        band = nx * 0.55 + ny * 1.35
        core = math.exp(-(band * band) * 22)
        lane = math.exp(-(band * band) * 5.5)
        rose = math.exp(-((nx - 0.22) ** 2 * 7 + (ny + 0.08) ** 2 * 9))
        teal = math.exp(-((nx + 0.28) ** 2 * 8 + (ny - 0.06) ** 2 * 7))
        violet = math.exp(-((nx + 0.05) ** 2 * 10 + (ny + 0.22) ** 2 * 8))
        r = 6 + int(150 * core + 62 * lane + 88 * rose + 12 * teal + 36 * violet)
        g = 8 + int(118 * core + 48 * lane + 28 * rose + 62 * teal + 18 * violet)
        b = 18 + int(72 * core + 36 * lane + 58 * rose + 74 * teal + 70 * violet)
        i = (y * w + x) * 3
        pix[i] = min(255, r)
        pix[i + 1] = min(255, g)
        pix[i + 2] = min(255, b)

def star(x, y, color, bright, radius):
    for dy in range(-radius, radius + 1):
        for dx in range(-radius, radius + 1):
            px, py = x + dx, y + dy
            if px < 0 or py < 0 or px >= w or py >= h:
                continue
            dist = math.sqrt(dx * dx + dy * dy)
            if dist > radius:
                continue
            fade = (1 - dist / (radius + 0.2)) * bright
            i = (py * w + px) * 3
            pix[i] = min(255, int(pix[i] + color[0] * fade))
            pix[i + 1] = min(255, int(pix[i + 1] + color[1] * fade))
            pix[i + 2] = min(255, int(pix[i + 2] + color[2] * fade))

warm = (255, 214, 160)
cool = (186, 205, 255)
rose = (255, 170, 190)
for _ in range(460):
    color = warm if rng.random() < 0.45 else cool if rng.random() < 0.75 else rose
    star(rng.randrange(w), rng.randrange(h), color, 0.35 + rng.random() * 0.7, 0 if rng.random() < 0.82 else 1)
for _ in range(16):
    star(rng.randrange(80, w - 80), rng.randrange(40, h - 40), warm, 1, 2)

png("/workspace/android-tv/app/src/main/res/drawable/space_bg.png", w, h, pix)
