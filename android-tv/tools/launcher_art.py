import math
import random
from PIL import Image, ImageDraw, ImageFilter, ImageFont

SANS = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"
INK = (7, 9, 16)
GOLD = (231, 194, 122)
ROSE = (196, 122, 138)
TEAL = (90, 190, 186)
CREAM = (244, 247, 251)


def milky(w, h, seed):
    rng = random.Random(seed)
    img = Image.new("RGB", (w, h), INK)
    pix = img.load()
    for y in range(h):
        for x in range(w):
            nx = (x - w * 0.5) / w
            ny = (y - h * 0.48) / h
            band = nx * 0.35 + ny * 1.15
            core = math.exp(-(band * band) * 18)
            lane = math.exp(-(band * band) * 4.2)
            rose = math.exp(-((nx - 0.16) ** 2 * 8 + (ny + 0.05) ** 2 * 10))
            teal = math.exp(-((nx + 0.22) ** 2 * 9 + (ny - 0.08) ** 2 * 8))
            r = 6 + int(150 * core + 50 * lane + 80 * rose + 8 * teal)
            g = 8 + int(120 * core + 40 * lane + 24 * rose + 55 * teal)
            b = 18 + int(70 * core + 30 * lane + 50 * rose + 70 * teal)
            pix[x, y] = (min(255, r), min(255, g), min(255, b))
    draw = ImageDraw.Draw(img)
    for _ in range(int(w * h / 900)):
        x = rng.randrange(w)
        y = rng.randrange(h)
        tone = rng.choice([CREAM, GOLD, ROSE, TEAL])
        size = 1 if rng.random() < 0.85 else 2
        draw.ellipse((x, y, x + size, y + size), fill=tone)
    return img


def rounded(img, radius):
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.size[0] - 1, img.size[1] - 1), radius, fill=255)
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.paste(img.convert("RGBA"), (0, 0))
    out.putalpha(mask)
    return out


def tv_set(canvas, box, screen_art):
    draw = ImageDraw.Draw(canvas)
    x0, y0, x1, y1 = box
    w = x1 - x0
    h = y1 - y0
    body = (18, 22, 34, 235)
    draw.rounded_rectangle((x0, y0, x1, y1), int(w * 0.12), fill=body, outline=GOLD, width=max(2, w // 48))
    pad = int(w * 0.08)
    screen = screen_art.resize((w - pad * 2, int(h * 0.62)), Image.Resampling.LANCZOS)
    canvas.paste(screen, (x0 + pad, y0 + pad))
    foot = int(w * 0.16)
    base_y = y1 + int(h * 0.04)
    draw.rectangle((x0 + w // 2 - foot // 5, y1, x0 + w // 2 + foot // 5, base_y), fill=GOLD)
    draw.rounded_rectangle((x0 + w // 2 - foot, base_y, x0 + w // 2 + foot, base_y + max(4, h // 18)), int(h * 0.04), fill=GOLD)
    # antenna
    ax = x0 + int(w * 0.72)
    ay = y0
    draw.line((ax, ay, ax - int(w * 0.16), ay - int(h * 0.22)), fill=GOLD, width=max(2, w // 64))
    draw.line((ax, ay, ax + int(w * 0.14), ay - int(h * 0.18)), fill=CREAM, width=max(2, w // 64))
    star = ay - int(h * 0.22)
    r = max(3, w // 40)
    draw.ellipse((ax - int(w * 0.16) - r, star - r, ax - int(w * 0.16) + r, star + r), fill=GOLD)


def icon():
    size = 512
    sky = milky(size, size, 3)
    art = rounded(sky, 96)
    screen = milky(320, 200, 9)
    tv_set(art, (96, 132, 416, 360), screen)
    art.resize((192, 192), Image.Resampling.LANCZOS).save(
        "/workspace/android-tv/app/src/main/res/drawable/ic_launcher.png", "PNG"
    )


def banner():
    w, h = 640, 360
    sky = milky(w, h, 5).convert("RGBA")
    screen = milky(300, 180, 8)
    tv_set(sky, (46, 78, 250, 250), screen)
    draw = ImageDraw.Draw(sky)
    title = ImageFont.truetype(SANS, 64)
    small = ImageFont.truetype(SANS, 22)
    draw.text((290, 118), "TV CORNER", font=title, fill=CREAM)
    draw.line((292, 198, 560, 198), fill=GOLD, width=3)
    draw.text((292, 214), "LIVE   ·   FILMS   ·   SERIES", font=small, fill=GOLD)
    sky.resize((320, 180), Image.Resampling.LANCZOS).convert("RGB").save(
        "/workspace/android-tv/app/src/main/res/drawable/tv_banner.png", "PNG"
    )


icon()
banner()
print("ok")
