"""Draws the original farm art, icons, menus and fonts.

Needs Python 3 and Pillow (pip install pillow). Run from anywhere:
    python tools/generate_farm_art.py

One farm tile is 128 x 64 units on screen. Each image gets an "anchor" in the
atlas: the ground point, in units from its bottom-left corner. Colours are
saved with premultiplied alpha, so mipmaps keep clean edges.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

from generate_placeholder_art import PADDING, SMOOTH, pack

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "android/src/main/assets"
OUT = ASSETS / "farm"
FONT = ROOT / "tools/fonts/BalooDa2.ttf"
SCALES = {"1x": 1.0, "1.5x": 1.5}
PAGE_SIZES = [(1024, 1024), (2048, 1024), (2048, 2048)]
INK = (78, 47, 27, 255)
SHADOW = (40, 30, 10, 80)


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(rgb(a), rgb(b)))


def rgb(color):
    if isinstance(color, str):
        return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5))
    return color[:3]


def noise(size, cell, seed, low, high):
    """Soft blotches between low and high brightness. The same seed gives the same result."""
    w, h = max(2, round(size[0] / cell)), max(2, round(size[1] / cell))
    image = Image.frombytes("L", (w, h), random.Random(seed).randbytes(w * h))
    return image.resize(size, Image.Resampling.BICUBIC).point(lambda v: round(low + (high - low) * v / 255))


class Art:
    """A drawing whose origin is the ground point. x goes right, y goes down."""

    def __init__(self, scale, left, right, top, bottom):
        self.k = scale * SMOOTH
        self.ox, self.oy = left, top
        self.size = (round((left + right) * scale), round((top + bottom) * scale))
        self.anchor = (left, bottom)
        big = (self.size[0] * SMOOTH, self.size[1] * SMOOTH)
        self.shade, self.body = Image.new("RGBA", big), Image.new("RGBA", big)
        self.d = ImageDraw.Draw(self.body)
        self.s = ImageDraw.Draw(self.shade)
        self.rng = random.Random(7)

    def at(self, p):
        return ((p[0] + self.ox) * self.k, (p[1] + self.oy) * self.k)

    def poly(self, color, points, edge=None, width=1.3):
        pts = [self.at(p) for p in points]
        self.d.polygon(pts, fill=color)
        if edge:
            self.d.line(pts + [pts[0]], fill=edge, width=round(width * self.k), joint="curve")

    def line(self, color, width, *points):
        self.d.line([self.at(p) for p in points], fill=color, width=max(1, round(width * self.k)), joint="curve")

    def oval(self, color, x, y, rx, ry, edge=None, width=1.3):
        a, b = self.at((x - rx, y - ry)), self.at((x + rx, y + ry))
        self.d.ellipse([*a, *b], fill=color, outline=edge, width=round(width * self.k) if edge else 0)

    def shadow(self, x, y, rx, ry):
        self.s.ellipse([*self.at((x - rx, y - ry)), *self.at((x + rx, y + ry))], fill=SHADOW)

    def shadow_poly(self, points):
        self.s.polygon([self.at(p) for p in points], fill=SHADOW)

    def rounded(self, x0, y0, x1, y1, r, top, bottom):
        a, b = self.at((x0, y0)), self.at((x1, y1))
        mask = Image.new("L", self.body.size)
        ImageDraw.Draw(mask).rounded_rectangle([*a, *b], r * self.k, fill=255)
        column = Image.new("RGBA", (1, 64))
        for i in range(64):
            column.putpixel((0, i), (*mix(top, bottom, i / 63), 255))
        height = max(1, round(b[1] - a[1]))
        self.body.paste(column.resize((self.body.size[0], height)), (0, round(a[1])), mask.crop((0, round(a[1]), self.body.size[0], round(a[1]) + height)))

    def finish(self, outline=1.5, grain=True):
        body = self.body
        if grain:
            r, g, b, a = body.split()
            texture = ImageChops.multiply(noise(body.size, 26 * self.k / 4, 3, 226, 255), noise(body.size, 6 * self.k / 4, 4, 236, 255))
            body = Image.merge("RGBA", [ImageChops.multiply(c, texture) for c in (r, g, b)] + [a])
        result = self.shade.filter(ImageFilter.GaussianBlur(1.5 * self.k))
        if outline:
            grown = body.getchannel("A").filter(ImageFilter.GaussianBlur(outline * self.k * 0.7)).point(lambda v: 255 if v > 28 else 0)
            edge = Image.new("RGBA", body.size, INK)
            edge.putalpha(grown)
            result = Image.alpha_composite(result, edge)
        result = Image.alpha_composite(result, body)
        small = result.convert("RGBa").resize(self.size, Image.Resampling.BOX)
        return Image.frombytes("RGBA", self.size, small.tobytes())


def P(gx, gy, h=0.0):
    return ((gx - gy) * 64, (gx + gy) * 32 - h)


def lerp(a, b, t):
    return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)


def quad(c, color, a, b, d, e, stripes=0, stripe_color=None, edge=INK, width=1.3):
    """Fills a-b-d-e. Stripes run from edge a-b to edge e-d."""
    c.poly(color, [a, b, d, e])
    for i in range(1, stripes):
        c.line(stripe_color, 1, lerp(a, b, i / stripes), lerp(e, d, i / stripes))
    if edge:
        c.line(edge, width, a, b, d, e, a)


def side_left(c, color, gy, x0, x1, z0, z1, **kw):
    """A panel facing down-left."""
    quad(c, color, P(x0, gy, z0), P(x1, gy, z0), P(x1, gy, z1), P(x0, gy, z1), **kw)


def side_right(c, color, gx, y0, y1, z0, z1, **kw):
    """A panel facing down-right."""
    quad(c, color, P(gx, y0, z0), P(gx, y1, z0), P(gx, y1, z1), P(gx, y0, z1), **kw)


def box(c, x0, x1, y0, y1, z0, z1, left, right, top, **kw):
    side_left(c, left, y1, x0, x1, z0, z1, **kw)
    side_right(c, right, x1, y0, y1, z0, z1, **kw)
    quad(c, top, P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1))


def house(c, x0, x1, y0, y1, h, rise, left, right, plank, roof, roof_line, over=0.12, tiles=7):
    """Walls with a gable facing down-left and one visible roof slope."""
    mid = (x0 + x1) / 2
    side_right(c, right, x1, y0, y1, 0, h, stripes=round((y1 - y0) * 8), stripe_color=plank)
    side_left(c, left, y1, x0, x1, 0, h, stripes=round((x1 - x0) * 8), stripe_color=plank)
    c.poly(left, [P(x0, y1, h), P(x1, y1, h), P(mid, y1, h + rise)], INK)
    drop = rise * over / (x1 - mid)
    ridge0, ridge1 = P(mid, y0 - over, h + rise), P(mid, y1 + over, h + rise)
    eave0, eave1 = P(x1 + over, y0 - over, h - drop), P(x1 + over, y1 + over, h - drop)
    c.poly(roof, [ridge0, eave0, eave1, ridge1])
    for i in range(1, tiles):
        c.line(roof_line, 1.1, lerp(ridge0, eave0, i / tiles), lerp(ridge1, eave1, i / tiles))
    for i in range(1, tiles * 2):
        for row in range(tiles):
            t = (i + 0.5 * (row % 2)) / (tiles * 2)
            c.line(roof_line, 0.9, lerp(lerp(ridge0, ridge1, t), lerp(eave0, eave1, t), row / tiles),
                   lerp(lerp(ridge0, ridge1, t), lerp(eave0, eave1, t), (row + 1) / tiles))
    c.line(INK, 1.5, ridge1, ridge0, eave0, eave1)
    trim = mix(roof, (60, 35, 20), 0.35)
    c.line(INK, 6.5, eave1, ridge1, P(x0 - over, y1 + over, h - drop))
    c.line(trim, 4, eave1, ridge1, P(x0 - over, y1 + over, h - drop))


def wheel(c, gx, gy, z, r, tyre="#4A3B30", hub="#C9A24A"):
    def ring(radius):
        return [P(gx, gy + radius / 74 * math.cos(a / 20 * math.tau), z + radius * math.sin(a / 20 * math.tau)) for a in range(20)]
    c.poly(tyre, ring(r), INK)
    c.poly(hub, ring(r * 0.55), INK)
    for i in range(0, 10, 2):
        c.line(INK, 1.2, ring(r * 0.5)[i], ring(r * 0.5)[i + 10])


def mound(c, x, y, rx, ry, colors):
    c.oval(colors[0], x, y, rx, ry)
    for _ in range(round(rx * 1.6)):
        a, t = c.rng.random() * math.tau, c.rng.random() ** 0.5 * 0.9
        c.oval(c.rng.choice(colors), x + rx * t * math.cos(a), y + ry * t * math.sin(a), 1.4, 1)


GRAIN = ["#E9BD54", "#F5D377", "#D9A63C"]


# Fields

def patch(c, base, dark, light, rows):
    """Bare ground for one field plot, two tiles wide, with uneven edges."""
    rng = c.rng
    e, steps = 0.95, 14
    corners = [(-e, -e), (e, -e), (e, e), (-e, e)]
    points = []
    for i in range(4):
        for s in range(steps):
            x, y = lerp(corners[i], corners[(i + 1) % 4], s / steps)
            points.append(P(x + rng.uniform(-.03, .03), y + rng.uniform(-.03, .03)))
    c.poly(base, points)
    if rows:
        for i in range(9):
            t = -0.84 + i * 0.21
            c.line(dark, 5, *[P(t + 0.05 + rng.uniform(-.015, .015), -0.88 + j * 0.176) for j in range(11)])
            c.line(light, 3, *[P(t - 0.04 + rng.uniform(-.015, .015), -0.88 + j * 0.176) for j in range(11)])
    for _ in range(90):
        x, y = P(rng.uniform(-.88, .88), rng.uniform(-.88, .88))
        c.oval(rng.choice([dark, light]), x, y, rng.uniform(1, 2.4), rng.uniform(.7, 1.4))


def soil_wild(c):
    patch(c, "#A98B55", "#93764A", "#BFA36B", False)
    for _ in range(46):
        x, y = P(c.rng.uniform(-.85, .85), c.rng.uniform(-.85, .85))
        for lean in (-3, 0, 3):
            c.line(c.rng.choice(["#7F9A3D", "#95AE4C", "#6B8735"]), 1.5, (x, y), (x + lean, y - c.rng.uniform(5, 9)))


def soil_plowed(c):
    patch(c, "#8D5F3A", "#6F4728", "#A8764A", True)


def soil_wet(c):
    patch(c, "#63402A", "#472B1B", "#7A5236", True)


def spots(c, step, edge=0.86):
    n = int(edge * 2 / step)
    found = [(-edge + step * (i + .5) + c.rng.uniform(-.3, .3) * step, -edge + step * (j + .5) + c.rng.uniform(-.3, .3) * step)
             for i in range(n) for j in range(n)]
    return [P(*p) for p in sorted(found, key=lambda p: p[0] + p[1])]


def leaf(c, color, x, y, dx, dy, width):
    """A leaf that rises and then droops."""
    tip = (x + dx, y + dy)
    bend = (x + dx * .55, y + min(dy, 0) - abs(dx) * .35)
    c.poly(color, [(x, y - width / 2), (bend[0], bend[1] - width / 2), tip, (bend[0], bend[1] + width / 2), (x, y + width / 2)])


def sprout(c):
    for x, y in spots(c, 0.24):
        for dx in (-6, 6):
            leaf(c, c.rng.choice(["#6FB544", "#86C957"]), x, y, dx, -5, 3)
        c.line("#5C9C38", 1.5, (x, y + 1), (x, y - 5))


def wheat_mid(c):
    for x, y in spots(c, 0.13):
        for lean in (-4, 0, 4):
            c.line(c.rng.choice(["#7DB547", "#94C655", "#6BA23D", "#A9CF60"]), 1.8, (x, y), (x + lean, y - c.rng.uniform(18, 27)))


def wheat_ripe(c):
    rng = c.rng
    for x, y in spots(c, 0.115, 0.92):
        height = rng.uniform(40, 52)
        for lean in (-5, 1, 6):
            top = (x + lean + rng.uniform(-2, 2), y - height + rng.uniform(-4, 4))
            c.line(rng.choice(["#C58F2C", "#D6A23A", "#B78024"]), 1.5, (x, y), top)
            color = rng.choice(["#EDBE4B", "#F6D26C", "#E2AC37", "#FBE08B"])
            c.poly(color, [(top[0] - 2.6, top[1] + 9), (top[0] - 2.2, top[1] + 1), (top[0] + lean * .3, top[1] - 6), (top[0] + 2.4, top[1] + 1), (top[0] + 2.2, top[1] + 9)])
            c.line("#B98527", .8, (top[0], top[1] + 8), (top[0] + lean * .2, top[1] - 3))


def corn_plant(c, x, y, height, ripe):
    rng = c.rng
    greens = ["#3F8A34", "#4F9F3E", "#62B34A", "#37792F"]
    c.line("#4B8B35", 2.6, (x, y), (x, y - height))
    for i in range(6 if ripe else 4):
        side = 1 if i % 2 else -1
        leaf(c, rng.choice(greens), x, y - height * (.18 + .13 * i), side * rng.uniform(12, 18), rng.uniform(-9, 5), 4.4)
    if ripe:
        for side in (-1, 1):
            cx, cy = x + side * 4.5, y - height * rng.uniform(.48, .66)
            c.oval("#F4C93C", cx, cy, 3.4, 7.5, "#C48F1E", .8)
            c.oval("#FFE680", cx - 1, cy - 2, 1.2, 3.5)
            leaf(c, "#74BF55", cx, cy + 7, side * 5, -7, 3.5)
        for dx in (-5, -2, 2, 5):
            c.line("#E3C069", 1.3, (x, y - height + 2), (x + dx, y - height - 9))


def corn_mid(c):
    for x, y in spots(c, 0.25):
        corn_plant(c, x, y, c.rng.uniform(26, 34), False)


def corn_ripe(c):
    for x, y in spots(c, 0.225, 0.9):
        corn_plant(c, x, y, c.rng.uniform(62, 74), True)


def fence(c, along_x):
    a, b = (P(-.5, 0), P(.5, 0)) if along_x else (P(0, -.5), P(0, .5))
    c.shadow_poly([(a[0], a[1] - 2), (b[0], b[1] - 2), (b[0], b[1] + 4), (a[0], a[1] + 4)])
    for z in (12, 23):
        p, q = (a[0], a[1] - z), (b[0], b[1] - z)
        c.line(INK, 7.4, p, q)
        c.line("#9A6A3F", 5, p, q)
        c.line("#B98652", 1.6, (p[0], p[1] - 1.5), (q[0], q[1] - 1.5))
    for x, y in (a, b):
        c.poly("#8A5C36", [(x - 4, y + 2), (x + 4, y + 2), (x + 4, y - 31), (x, y - 34), (x - 4, y - 31)], INK)
        c.line("#B98652", 1.6, (x - 1.5, y), (x - 1.5, y - 30))


# Buildings

def grass_pad(c, r):
    rng = c.rng
    points = [P(r * math.cos(a) * rng.uniform(.96, 1.04), r * math.sin(a) * rng.uniform(.96, 1.04)) for a in [i / 40 * math.tau for i in range(40)]]
    c.s.polygon([c.at(p) for p in points], fill=(150, 118, 66, 150))


def silo(c, gx, gy, r, h):
    x, y = P(gx, gy)
    c.poly("#9FAAB0", [(x - r, y), (x + r, y), (x + r, y - h), (x - r, y - h)])
    c.oval("#9FAAB0", x, y, r, r / 2)
    for i, color in enumerate(("#B7C1C6", "#D3DBDE", "#E6ECEE", "#C6D0D4")):
        x0 = x - r * .8 + i * r * .3
        c.poly(color, [(x0, y + r * .3), (x0 + r * .3, y + r * .42), (x0 + r * .3, y - h), (x0, y - h)])
    for i in range(1, 6):
        z = y - h * i / 6
        c.line("#7C888E", 1.2, *[(x + r * math.cos(a / 12 * math.pi), z + r / 2 * math.sin(a / 12 * math.pi)) for a in range(13)])
    c.line(INK, 1.5, (x - r, y - h), (x - r, y), *[(x - r * math.cos(a / 12 * math.pi), y + r / 2 * math.sin(a / 12 * math.pi)) for a in range(13)], (x + r, y - h))
    rim = [(x + r * 1.06 * math.cos(a / 24 * math.tau), y - h + r * .53 * math.sin(a / 24 * math.tau)) for a in range(24)]
    c.poly("#8C989E", rim, INK)
    top = (x, y - h - r * .85)
    c.poly("#A9B4B9", [rim[12], *[rim[i] for i in range(11, 0, -1)], rim[0], top], INK)
    c.poly("#C9D2D6", [rim[10], rim[9], rim[8], rim[7], top])
    c.oval("#8C989E", *top, 5, 4, INK)


def pipe(c, *points):
    c.line(INK, 10, *points)
    c.line("#9BA6AB", 7, *points)
    c.line("#D3DBDE", 2, *[(x - 1.5, y - 1.5) for x, y in points])


def gear(c, x, y, r, color="#7D7468"):
    c.poly(color, [(x + (r if i % 4 < 2 else r * .76) * math.cos(i / 32 * math.tau), y + (r if i % 4 < 2 else r * .76) * math.sin(i / 32 * math.tau)) for i in range(32)], INK)
    c.oval("#A39A8C", x, y, r * .5, r * .5, INK)
    c.oval("#4E463D", x, y, r * .2, r * .2)


def sack(c, x, y, s=1.0):
    c.poly("#D9BE8C", [(x - 11 * s, y), (x - 13 * s, y - 9 * s), (x - 9 * s, y - 17 * s), (x + 9 * s, y - 17 * s), (x + 13 * s, y - 9 * s), (x + 11 * s, y)], INK, 1.1)
    c.line("#F0DCB2", 2 * s, (x - 8 * s, y - 14 * s), (x + 6 * s, y - 14 * s))
    c.oval("#A9854F", x, y - 8 * s, 3.5 * s, 3.5 * s)


def feed_mill(c):
    grass_pad(c, 2.0)
    c.shadow_poly([P(-1.3, 1.45), P(1.6, 1.45), P(1.6, -1.2), P(-1.3, -1.2)])
    wood, dark = "#A8713F", "#C48A50"
    silo(c, .55, -1.25, 30, 150)
    silo(c, 1.35, -1.0, 32, 128)
    box(c, -.35, .3, -.95, -.3, 100, 236, wood, dark, "#8C5A33", stripes=6, stripe_color="#8C5A33")
    side_left(c, "#4E3A2C", -.3, -.17, .1, 190, 216)
    side_right(c, "#4E3A2C", .3, -.75, -.5, 190, 216)
    c.poly("#8E4B35", [P(-.45, -.2, 232), P(.4, -.2, 232), P(.4, -1.05, 232), P(-.02, -.62, 274)], INK)
    c.poly("#B4684A", [P(.4, -.2, 232), P(.4, -1.05, 232), P(-.02, -.62, 274)], INK)
    house(c, -1.2, .8, -.95, 1.0, 92, 84, wood, dark, "#8C5A33", "#A5654A", "#7F4733", tiles=6)
    side_left(c, "#3A291E", 1.0, -.62, .22, 0, 66)
    side_left(c, "#F0DCAE", 1.0, -.72, -.62, 0, 72)
    side_left(c, "#F0DCAE", 1.0, .22, .32, 0, 72)
    side_left(c, "#F0DCAE", 1.0, -.72, .32, 66, 75)
    side_left(c, "#F0DCAE", 1.0, -.42, .02, 98, 134)
    side_left(c, "#5C3D24", 1.0, -.35, -.05, 103, 129)
    mound(c, *P(-.2, 1.08, 4), 28, 13, GRAIN)
    # Porch with machinery on the right.
    box(c, .8, 1.5, -.5, 1.05, 0, 12, "#8A5C36", "#9C6A40", "#C0915E", stripes=8, stripe_color="#6F4728")
    gear(c, *P(.8, .62, 62), 19)
    gear(c, *P(.8, .22, 42), 14, "#93897B")
    quad(c, "#B06F52", P(.75, -.5, 86), P(1.6, -.5, 62), P(1.6, .95, 62), P(.75, .95, 86), stripes=8, stripe_color="#7F4733")
    for gy in (-.42, .88):
        c.line(INK, 6.5, P(1.45, gy, 10), P(1.45, gy, 66))
        c.line("#8A5C36", 4, P(1.45, gy, 10), P(1.45, gy, 66))
    for gx, gy, z in ((1.05, .55, 12), (1.3, .75, 12), (1.18, .66, 27)):
        sack(c, *P(gx, gy, z))
    pipe(c, P(.3, -.6, 214), P(.9, -.75, 214), P(1.0, -.6, 100))
    pipe(c, P(.3, -.8, 226), P(.55, -1.2, 212), P(.55, -1.25, 178))


def timber(c, *points):
    c.line(INK, 6.5, *points)
    c.line("#8A5C36", 4.2, *points)


def glow_window(c, points, cross=True):
    c.poly("#7A4C2A", [lerp(lerp(points[0], points[2], .5), p, 1.25) for p in points], INK)
    c.poly("#FFD873", points)
    if cross:
        c.line("#7A4C2A", 1.6, lerp(points[0], points[1], .5), lerp(points[3], points[2], .5))
        c.line("#7A4C2A", 1.6, lerp(points[0], points[3], .5), lerp(points[1], points[2], .5))


def left_window(gy, x0, x1, z0, z1):
    return [P(x0, gy, z0), P(x1, gy, z0), P(x1, gy, z1), P(x0, gy, z1)]


def right_window(gx, y0, y1, z0, z1):
    return [P(gx, y1, z0), P(gx, y0, z0), P(gx, y0, z1), P(gx, y1, z1)]


def loaf(c, x, y, s=1.0):
    c.oval("#D58A3C", x, y, 9 * s, 5.5 * s, INK, 1.1)
    c.oval("#EDB565", x - 1 * s, y - 1.5 * s, 6 * s, 2.6 * s)
    for dx in (-3.5, 0.5, 4.5):
        c.line("#A8622A", 1.1 * s, (x + dx * s, y - 4 * s), (x + (dx - 1.5) * s, y + 1 * s))


def bakery(c):
    grass_pad(c, 1.9)
    c.shadow_poly([P(-1.0, 1.1), P(1.2, 1.1), P(1.2, -1.0), P(-1.0, -1.0)])
    x0, x1, y0, y1, h, rise = -.95, .85, -.95, .8, 80, 92
    box(c, .1, .42, -.78, -.46, 100, 226, "#A9543B", "#C46A4C", "#7F3D2B", stripes=0)
    for z in range(112, 222, 11):
        c.line("#8A412D", 1, P(.1, -.46, z), P(.42, -.46, z), P(.42, -.78, z))
    box(c, .05, .47, -.83, -.41, 222, 232, "#B9AFA0", "#D2C8B8", "#6B6258")
    house(c, x0, x1, y0, y1, h, rise, "#F2E2BE", "#FBF0D4", "#EBD9B2", "#D9743C", "#A64F27", tiles=8)
    for gx in (x0, -.35, .25, x1):
        timber(c, P(gx, y1, 0), P(gx, y1, h))
    timber(c, P(x0, y1, h), P(x1, y1, h))
    timber(c, P(-.05, y1, h), P(-.05, y1, h + 60))
    timber(c, P(-.5, y1, h + 4), P(-.05, y1, h + 44), P(.42, y1, h + 4))
    for gy in (y0, -.1, y1):
        timber(c, P(x1, gy, 0), P(x1, gy, h - 12))
    # Stone arch and door.
    side_left(c, "#A79C8D", y1, -.3, .22, 0, 54)
    c.poly("#A79C8D", [P(-.3, y1, 52), P(.22, y1, 52), P(.13, y1, 66), P(-.04, y1, 70), P(-.21, y1, 66)], INK)
    c.poly("#8A5530", [P(-.21, y1, 0), P(.13, y1, 0), P(.13, y1, 48), P(-.04, y1, 60), P(-.21, y1, 48)], INK)
    for gx in (-.12, -.04, .04):
        c.line("#63391E", 1.2, P(gx, y1, 2), P(gx, y1, 52))
    glow_window(c, left_window(y1, -.14, .06, 34, 48))
    glow_window(c, left_window(y1, -.8, -.5, 28, 56))
    glow_window(c, left_window(y1, .4, .7, 28, 56))
    glow_window(c, right_window(x1, .15, .6, 26, 54))
    # Shop awning and counter.
    quad(c, "#C98B52", P(x1, -.85, 62), P(1.45, -.85, 46), P(1.45, .0, 46), P(x1, .0, 62), stripes=6, stripe_color="#8A5C36")
    for gy in (-.8, -.05):
        timber(c, P(1.4, gy, 0), P(1.4, gy, 46))
    box(c, .95, 1.4, .35, 1.25, 0, 26, "#9C6A40", "#B47C4C", "#D9AE78", stripes=6, stripe_color="#7A4C2A")
    for i in range(6):
        loaf(c, *P(1.05 + .22 * (i % 2), .5 + .28 * (i // 2), 31), .95)
    for z in (10, 28, 46):
        side_left(c, "#8A5C36", 1.12, -1.15, -.5, z, z + 4)
        for gx in (-1.02, -.82, -.62):
            loaf(c, *P(gx, 1.12, z + 9), .85)
    for gx in (-1.17, -.48):
        timber(c, P(gx, 1.12, 0), P(gx, 1.12, 66))


def coop(c):
    c.shadow_poly([P(-.75, .75), P(.75, .75), P(.75, -.6), P(-.75, -.6)])
    for gx, gy in ((-.5, .45), (.5, .45), (.5, -.45)):
        timber(c, P(gx, gy, 0), P(gx, gy, 18))
    c.poly("#8F3A2C", [P(-.55, .5, 14), P(.55, .5, 14), P(.55, -.5, 14), P(.55, -.5, 20), P(.55, .5, 20), P(-.55, .5, 20)])
    up = 16
    old = c.oy
    c.oy -= up
    house(c, -.6, .6, -.5, .5, 46, 52, "#C04A38", "#D8604B", "#97382A", "#A9764A", "#7A4F2E", tiles=5)
    side_left(c, "#F5E6C8", .5, -.26, .26, 0, 40)
    side_left(c, "#4A2D1C", .5, -.18, .18, 0, 34)
    glow_window(c, right_window(.6, -.2, .2, 16, 34))
    c.oy = old
    quad(c, "#C0915E", P(-.16, .5, up), P(.16, .5, up), P(.16, 1.05, 0), P(-.16, 1.05, 0))
    for i in range(1, 6):
        c.line("#7A4C2A", 1.8, lerp(P(-.16, .5, up), P(-.16, 1.05, 0), i / 6), lerp(P(.16, .5, up), P(.16, 1.05, 0), i / 6))


def crate(c, gx, gy, colors, z=0):
    box(c, gx - .2, gx + .2, gy - .2, gy + .2, z, z + 16, "#A8713F", "#C48A50", "#6F4728", stripes=3, stripe_color="#7A4C2A")
    for i in range(9):
        c.oval(colors[i % len(colors)], *P(gx - .12 + .12 * (i % 3), gy - .12 + .12 * (i // 3), z + 19), 4.6, 4.2, INK, .9)


def market(c):
    c.shadow_poly([P(-.8, .9), P(.9, .9), P(.9, -.7), P(-.8, -.7)])
    for gx, gy in ((-.65, -.55), (.65, -.55)):
        timber(c, P(gx, gy, 0), P(gx, gy, 104))
    box(c, -.7, .7, -.05, .5, 0, 32, "#A8713F", "#C48A50", "#DDB47E", stripes=9, stripe_color="#7A4C2A")
    for i, (gx, colors) in enumerate(((-.42, ["#F4C93C", "#FFE07A"]), (0, ["#E8573C", "#F0785C"]), (.42, ["#8CC653", "#A7D86E"]))):
        crate(c, gx, .22, colors, 32)
    for gx in (-.65, .65):
        timber(c, P(gx, .5, 0), P(gx, .5, 86))
    n = 8
    for i in range(n):
        gx0, gx1 = -.85 + 1.7 * i / n, -.85 + 1.7 * (i + 1) / n
        color = "#E4573D" if i % 2 else "#FFF3DC"
        c.poly(color, [P(gx0, -.65, 128), P(gx1, -.65, 128), P(gx1, .75, 88), P(gx0, .75, 88)])
        mid = P((gx0 + gx1) / 2, .75, 76)
        c.poly(color, [P(gx0, .75, 89), P(gx1, .75, 89), P(gx1, .75, 80), mid, P(gx0, .75, 80)], INK, 1)
    c.line(INK, 1.5, P(-.85, .75, 88), P(-.85, -.65, 128), P(.85, -.65, 128), P(.85, .75, 88), P(-.85, .75, 88))
    crate(c, 1.0, .3, ["#F08A2C", "#F7A552"])
    sack(c, *P(.98, .85), 1.1)


# Decorations

def tree(c):
    c.shadow(0, 2, 46, 20)
    c.poly("#7B5233", [(-9, 4), (-6, -50), (6, -50), (9, 4)], INK)
    c.line("#9A6A3F", 2.5, (-2, 0), (-1, -44))
    blobs = [(-34, -64, 26), (32, -62, 27), (0, -58, 28), (-22, -94, 27), (24, -92, 27), (0, -114, 25)]
    for x, y, r in blobs:
        c.oval("#3F7F2F", x, y, r + 1.5, r * .9 + 1.5)
    for x, y, r in blobs:
        c.oval("#5A9E3D", x - 2, y - 3, r * .9, r * .8)
    for _ in range(150):
        x, y, r = c.rng.choice(blobs)
        a, t = c.rng.random() * math.tau, c.rng.random() ** .5
        px, py = x + r * t * math.cos(a), y + r * .85 * t * math.sin(a)
        light = py - y < -r * .1
        c.oval(c.rng.choice(["#7DBF50", "#92CF60", "#6CB046"] if light else ["#4A8C35", "#549838", "#3F7F2F"]), px, py, 4.2, 3)


def bush(c):
    c.shadow(0, 0, 32, 12)
    blobs = [(-17, -10, 15), (16, -10, 16), (0, -17, 18)]
    for x, y, r in blobs:
        c.oval("#4A8C35", x, y, r, r * .85)
    for _ in range(60):
        x, y, r = c.rng.choice(blobs)
        a, t = c.rng.random() * math.tau, c.rng.random() ** .5 * .9
        c.oval(c.rng.choice(["#6CB046", "#7DBF50", "#5A9E3D"]), x + r * t * math.cos(a), y + r * .8 * t * math.sin(a), 3.5, 2.6)
    for x, y in ((-18, -14), (-6, -24), (8, -12), (18, -18), (2, -6)):
        c.oval("#F48FB1", x, y, 2.6, 2.4)


def sunflowers(c):
    c.shadow(0, 0, 34, 12)
    for x, y, h in ((-22, -4, 50), (2, -8, 62), (24, -3, 46), (-9, 5, 38), (13, 6, 42)):
        c.line("#4F8F38", 3, (x, y), (x, y - h))
        leaf(c, "#5FA845", x, y - h * .4, -12, -4, 6)
        leaf(c, "#6FB850", x, y - h * .55, 12, -4, 6)
        for i in range(12):
            a = i / 12 * math.tau
            c.oval("#FFC928" if i % 2 else "#F6B31A", x + 8 * math.cos(a), y - h + 8 * math.sin(a), 4.2, 4.2)
        c.oval("#6B3F1D", x, y - h, 6.2, 6.2, "#4E2D14", 1)


def barrel(c):
    c.shadow(0, 0, 17, 8)
    c.poly("#A8713F", [(-12, 1), (-15, -15), (-12, -31), (12, -31), (15, -15), (12, 1)])
    c.oval("#A8713F", 0, 1, 12, 5)
    c.poly("#C48A50", [(-6, 5), (-7, -15), (-6, -31), (1, -31), (1, -15), (1, 6)])
    for y in (-6, -24):
        c.line("#5E6469", 3, (-14, y), (-7, y + 4), (7, y + 4), (14, y))
    c.oval("#7A4C2A", 0, -31, 12, 5, INK)


def sacks(c):
    c.shadow(0, 0, 30, 11)
    for x, y in ((-14, -5), (13, -6), (-1, 3), (0, -18)):
        sack(c, x, y, 1.15)


def hay(c):
    c.shadow(0, 2, 42, 18)
    box(c, -.32, .32, -.22, .22, 0, 30, "#DDAE45", "#EBC25E", "#F7DB87", stripes=10, stripe_color="#C08E2E")
    for t in (-.12, .12):
        c.line("#A8622A", 2, P(t, .22, 0), P(t, .22, 30), P(t, -.22, 30))


def trough(c):
    c.shadow(0, 2, 42, 15)
    box(c, -.42, .42, -.16, .16, 0, 14, "#8A5C36", "#A8713F", "#C0915E", stripes=4, stripe_color="#6F4728")
    quad(c, "#6EC1E8", P(-.36, -.11, 14), P(.36, -.11, 14), P(.36, .11, 14), P(-.36, .11, 14))
    c.line("#C9ECFA", 2, P(-.25, -.02, 14), P(.1, -.02, 14))


def cart_body(c, gy):
    box(c, -.3, .3, gy - .42, gy + .42, 14, 38, "#A8713F", "#C48A50", "#7A4C2A", stripes=4, stripe_color="#7A4C2A")
    mound(c, *P(0, gy, 40), 34, 16, GRAIN)
    wheel(c, .33, gy, 13, 14, "#7A4C2A", "#C0915E")


def cart(c):
    c.shadow(0, 2, 50, 22)
    c.line(INK, 6, P(-.2, .4, 20), P(-.2, 1.0, 3))
    c.line("#9A6A3F", 3.6, P(-.2, .4, 20), P(-.2, 1.0, 3))
    cart_body(c, 0)
    c.line(INK, 6, P(.22, .42, 20), P(.22, 1.0, 3))
    c.line("#9A6A3F", 3.6, P(.22, .42, 20), P(.22, 1.0, 3))


def tractor(c):
    c.shadow_poly([P(-.4, 1.35), P(.5, 1.35), P(.5, -1.4), P(-.4, -1.4)])
    cart_body(c, -.85)
    c.line(INK, 5, P(0, -.4, 18), P(0, -.1, 18))
    wheel(c, -.28, .1, 22, 22)
    wheel(c, -.22, 1.05, 13, 13)
    box(c, -.22, .22, -.15, .4, 20, 42, "#B98D3F", "#D3A64E", "#C79A46")
    box(c, -.17, .17, .4, 1.2, 20, 50, "#B98D3F", "#D9AE57", "#E8C473")
    side_left(c, "#5E5348", 1.2, -.12, .12, 24, 46, stripes=5, stripe_color="#3E362E")
    c.oval("#FFF0B0", *P(-.13, 1.2, 42), 3.4, 3.4, INK, 1)
    c.oval("#FFF0B0", *P(.13, 1.2, 42), 3.4, 3.4, INK, 1)
    c.line(INK, 5.5, P(.05, .8, 50), P(.05, .8, 82))
    c.line("#6B635A", 3, P(.05, .8, 50), P(.05, .8, 81))
    box(c, -.13, .13, -.05, .1, 42, 48, "#5C3D24", "#7A4C2A", "#8F5C34")
    side_left(c, "#7A4C2A", -.07, -.13, .13, 46, 66)
    c.line(INK, 3, P(0, .4, 44), P(0, .27, 62))
    c.oval(None, *P(0, .27, 63), 8, 4.5, INK, 2)
    wheel(c, .3, .1, 22, 23)
    wheel(c, .24, 1.05, 13, 14)


def chicken(c, body, wing, tail, step, peck=False):
    c.shadow(0, 0, 13, 5)
    for i, x in enumerate((-3, 4)):
        dx = (3 if i else -3) * step
        c.line("#E39A2D", 2.2, (x, -9), (x + dx, 0), (x + dx + 3, 0))
    b = -1.5 * abs(step)
    c.poly(tail, [(-10, -17 + b), (-21, -31 + b), (-14, -30 + b), (-11, -33 + b), (-3, -22 + b)])
    c.oval(body, 0, -17 + b, 13, 10)
    c.poly(body, [(3, -23 + b), (13, -14 + b), (14, -29 + b), (8, -32 + b)] if not peck else [(3, -23), (6, -11), (17, -9), (16, -17)])
    c.oval(wing, -2, -17 + b, 8, 5.5)
    hx, hy = (11, -31 + b) if not peck else (18, -10)
    for dx in (-3, 0, 3):
        c.oval("#DB3A2E", hx + dx, hy - 6, 2.4, 2.8)
    c.oval(body, hx, hy, 6, 6)
    c.poly("#F2A531", [(hx + 5, hy - 2), (hx + 11, hy + 1), (hx + 5, hy + 3)] if not peck else [(hx + 2, hy + 4), (hx + 6, hy + 10), (hx + 6, hy + 2)])
    c.oval("#DB3A2E", hx + 5, hy + 5, 2, 3)
    c.oval("#2B1B10", hx + 2, hy - 1, 1.2, 1.4)


# Icons, drawn on a 64 x 64 square with the origin in the middle

def icon_wheat(c):
    for lean in (-14, 0, 14):
        c.line("#C58F2C", 3, (lean * .2, 26), (lean, -8))
        for i in range(4):
            for side in (-1, 1):
                c.oval("#F2C450" if i % 2 else "#FBE08B", lean + side * 3.6, -8 - i * 5.5, 3.8, 4.6, "#B98527", .9)
    c.line("#C04A38", 5, (-7, 13), (7, 13))


def icon_corn(c):
    c.oval("#F4C93C", 0, -6, 12, 23)
    for row in range(8):
        for col in (-7, 0, 7):
            c.oval("#FFE27A", col, -23 + row * 5, 3, 2.1)
    c.poly("#5FA845", [(-2, 28), (-20, 4), (-14, -12), (-4, 10)], INK)
    c.poly("#74BF55", [(2, 28), (20, 4), (14, -12), (4, 10)], INK)


def icon_egg(c):
    c.oval("#F6E3C6", 0, 6, 17, 19)
    c.oval("#F6E3C6", 0, -3, 13.5, 19)
    c.oval("#FFFFFF", -5, -7, 4, 7)


def icon_feed(c):
    sack(c, 0, 26, 1.9)
    mound(c, 0, -7, 15, 6, GRAIN)


def icon_bread(c):
    loaf(c, 0, 4, 2.9)


def icon_muffin(c):
    c.poly("#C04A38", [(-15, 4), (15, 4), (11, 26), (-11, 26)], INK)
    for x in (-7, 0, 7):
        c.line("#8F3A2C", 2, (x * 1.2, 5), (x * .9, 25))
    c.oval("#E9B24A", 0, -3, 21, 14, INK)
    c.oval("#F7D27C", -4, -8, 12, 6)
    for x, y in ((-10, -1), (3, -5), (11, 1), (0, 4)):
        c.oval("#FFE98F", x, y, 2.6, 2.2)


def icon_coin(c):
    c.oval("#D9931E", 0, 0, 27, 27, "#A8661A", 2)
    c.oval("#FFC935", 0, -1, 22, 22, "#E8A420", 2)
    c.poly("#FFE488", [(0, -14), (4, -5), (13, -4), (6, 3), (8, 13), (0, 8), (-8, 13), (-6, 3), (-13, -4), (-4, -5)])


def icon_gem(c):
    top, wide, tip = -20, -6, 26
    c.poly("#B63FD6", [(-16, top), (16, top), (27, wide), (0, tip), (-27, wide)])
    c.poly("#E38AF5", [(-16, top), (16, top), (10, wide), (-10, wide)])
    c.poly("#CF62EA", [(-27, wide), (-10, wide), (0, tip)])
    c.poly("#F6C8FF", [(-16, top), (-10, wide), (-27, wide)])
    c.poly("#8F2BB0", [(27, wide), (10, wide), (0, tip)])


def icon_plow(c):
    c.line(INK, 9, (17, -25), (-8, 9))
    c.line("#B98652", 6, (17, -25), (-8, 9))
    c.poly("#AEB9BF", [(-12, 0), (3, 11), (-6, 25), (-20, 26), (-22, 12)], INK)
    c.poly("#DDE5E8", [(-12, 3), (-5, 8), (-17, 22), (-19, 13)])


def icon_water(c):
    c.line(INK, 7.5, (12, 6), (27, -12))
    c.line("#7FA9BF", 5, (12, 6), (27, -12))
    c.poly("#7FA9BF", [(-16, -8), (13, -8), (16, 20), (-19, 20)], INK)
    c.poly("#A9CBDB", [(-13, -5), (-4, -5), (-5, 17), (-15, 17)])
    c.line(INK, 5, (-14, -8), (-12, -22), (8, -22), (10, -8))
    c.oval("#55B7E8", 25, 4, 3, 4.5)
    c.oval("#55B7E8", 29, 14, 3, 4.5)


def icon_harvest(c):
    points = [(4 + 21 * math.cos(a), -5 + 19 * math.sin(a)) for a in [math.radians(d) for d in range(-200, 40, 12)]]
    inner = [(3 + 14 * math.cos(a), -1 + 13 * math.sin(a)) for a in [math.radians(d) for d in range(40, -200, -12)]]
    c.poly("#CBD5DA", points + inner, INK)
    c.line(INK, 9, (-15, 4), (-21, 27))
    c.line("#A8622A", 6, (-15, 4), (-21, 27))


def icon_drop(c):
    c.poly("#4FB3E8", [(0, -24), (15, 5), (-15, 5)])
    c.oval("#4FB3E8", 0, 8, 16, 15)
    c.oval("#C9ECFA", -6, 8, 4, 7)


def icon_lock(c):
    c.line(INK, 10, (-10, 0), (-10, -12), (-5, -20), (5, -20), (10, -12), (10, 0))
    c.line("#C9D2D6", 6, (-10, 0), (-10, -12), (-5, -20), (5, -20), (10, -12), (10, 0))
    c.rounded(-17, -3, 17, 24, 5, "#FFD35C", "#E2A02B")
    c.oval("#7A4C2A", 0, 8, 4, 4)
    c.line("#7A4C2A", 4, (0, 8), (0, 16))


def icon_gear(c):
    gear(c, 0, 0, 25, "#F5E6C8")
    c.oval("#7A4C2A", 0, 0, 9, 9)


def icon_star(c):
    c.poly("#FFD23F", [((24 if i % 2 == 0 else 11) * math.sin(i / 10 * math.tau), -(24 if i % 2 == 0 else 11) * math.cos(i / 10 * math.tau)) for i in range(10)])


def shield(c):
    c.poly("#E0A63A", [(0, -40), (34, -28), (32, 10), (0, 42), (-32, 10), (-34, -28)])
    c.poly("#1F7F8C", [(0, -33), (28, -23), (26, 7), (0, 34), (-26, 7), (-28, -23)], "#8A5C1E", 1.5)
    c.poly("#35A6B3", [(0, -33), (0, 34), (-26, 7), (-28, -23)])


def smoke(c):
    c.oval((255, 255, 255, 150), 0, 0, 13, 13)


def bubble(c):
    c.poly("#FFF8E6", [(-6, -8), (6, -8), (0, 1)])
    c.oval("#FFF8E6", 0, -26, 21, 21)


# Menus: stretched as nine-patches, so corners keep their shape

def frame(c, half, border, outer, inner, radius):
    c.rounded(-half, -half, half, half, radius, INK, INK)
    c.rounded(-half + 1.5, -half + 1.5, half - 1.5, half - 1.5, radius - 1.5, *outer)
    if inner:
        c.rounded(-half + border, -half + border, half - border, half - border, max(3, radius - border), INK, INK)
        c.rounded(-half + border + 1.2, -half + border + 1.2, half - border - 1.2, half - border - 1.2, max(3, radius - border - 1), *inner)


NINE = {
    "ui_wood": (32, 7, ("#C98B52", "#8A5A33"), ("#8F6038", "#74492A"), 14),
    "ui_paper": (40, 11, ("#C98B52", "#8A5A33"), ("#FFF4DA", "#F3DDB0"), 18),
    "ui_card": (24, 2.5, ("#E3C691", "#CFA968"), ("#FFFAEC", "#FBEBC8"), 10),
    "ui_slot": (30, 5, ("#C98B52", "#8A5A33"), ("#F6DFB0", "#E2BF85"), 13),
    "ui_slot_on": (30, 5, ("#FFE27A", "#F2A72E"), ("#FFF6D5", "#FFE3A0"), 13),
    "ui_green": (26, 4, ("#A6DC5F", "#4E8F2B"), ("#7CC242", "#5BA232"), 12),
    "ui_grey": (26, 4, ("#C9C0B2", "#8D8478"), ("#ADA497", "#968D80"), 12),
    "ui_red": (26, 4, ("#F09A78", "#A8432E"), ("#DE6548", "#C24F36"), 12),
    "ui_bar": (12, 0, ("#5B3A22", "#6E482B"), None, 9),
    "ui_fill": (12, 0, ("#A8F08A", "#3FB56B"), None, 9),
}


def images(scale):
    result = {}

    def add(name, paint, left, right, top, bottom, *args, **finish):
        art = Art(scale, left, right, top, bottom)
        paint(art, *args)
        result[name] = (art.finish(**finish), art.anchor)

    for paint in (soil_wild, soil_plowed, soil_wet):
        add(paint.__name__, paint, 132, 132, 72, 68, outline=0)
    for paint, top in ((sprout, 80), (wheat_mid, 96), (wheat_ripe, 128), (corn_mid, 110), (corn_ripe, 156)):
        add(paint.__name__, paint, 140, 140, top, 68, outline=1.1)
    add("fence_x", fence, 40, 40, 56, 24, True)
    add("fence_y", fence, 40, 40, 56, 24, False)
    add("feed_mill", feed_mill, 184, 204, 320, 104)
    add("bakery", bakery, 176, 176, 270, 100)
    add("coop", coop, 100, 88, 140, 52)
    add("market", market, 116, 120, 176, 76)
    add("tree", tree, 68, 68, 144, 26)
    add("bush", bush, 40, 40, 44, 16)
    add("sunflowers", sunflowers, 44, 44, 88, 18)
    add("barrel", barrel, 24, 24, 42, 14)
    add("sacks", sacks, 40, 40, 46, 16)
    add("hay", hay, 52, 52, 60, 28)
    add("trough", trough, 52, 52, 44, 26)
    add("cart", cart, 80, 60, 80, 50)
    add("tractor", tractor, 124, 128, 112, 72)
    for breed, colors in (("leghorn", ("#FFFDF6", "#E9E2D2", "#F3ECDD")), ("rhode_island_red", ("#C4672F", "#99481F", "#5E3420"))):
        for index, (step, peck) in enumerate(((0, False), (1, False), (-1, False), (0, True))):
            add(f"{breed}_{index}", chicken, 32, 32, 48, 12, *colors, step, peck, outline=1.2)
    for paint in (icon_wheat, icon_corn, icon_egg, icon_feed, icon_bread, icon_muffin, icon_coin, icon_gem, icon_plow,
                  icon_water, icon_harvest, icon_drop, icon_lock, icon_gear, icon_star):
        name = {"icon_feed": "icon_poultry_feed", "icon_muffin": "icon_corn_muffin"}.get(paint.__name__, paint.__name__)
        add(name, paint, 32, 32, 32, 32, outline=1.3)
    add("ui_shield", shield, 40, 40, 46, 48, grain=False)
    add("smoke", smoke, 16, 16, 16, 16, outline=0, grain=False)
    add("bubble", bubble, 24, 24, 50, 4, outline=1.2, grain=False)
    for name, (half, *rest) in NINE.items():
        add(name, frame, half, half, half, half, half, *rest, outline=0, grain=False)
    white = Image.new("RGBA", (8, 8), "white")
    result["white"] = (white, (0, 0))
    return result


def write_atlas(label, scale):
    drawn = images(scale)
    for width, height in PAGE_SIZES:
        places = pack({name: image for name, (image, _) in drawn.items()}, width, height)
        if places:
            break
    else:
        raise SystemExit(f"The {label} images do not fit on one page")
    page = Image.new("RGBA", (width, height))
    lines = [f"farm_{label}.png", f"size:{width},{height}", "format:RGBA8888",
             "filter:MipMapLinearNearest,Linear", "repeat:none", "pma:true"]
    for name in sorted(places):
        image, anchor = drawn[name]
        x, y = places[name]
        page.paste(image, (x, y))
        if name == "white":  # stay away from the soft edge
            lines += [name, f"bounds:{x + 2},{y + 2},4,4", "anchor:0,0"]
        else:
            lines += [name, f"bounds:{x},{y},{image.width},{image.height}", f"anchor:{anchor[0]},{anchor[1]}"]
    page.save(OUT / f"farm_{label}.png", optimize=True)
    (OUT / f"farm_{label}.atlas").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(f"{label}: {width}x{height}, {len(places)} images")


def write_ground():
    """The whole ground as one picture: 2560 x 1280 units, stored at 2048 x 1024."""
    farm = json.loads((ASSETS / "content/map.json").read_text(encoding="utf-8"))
    big, k = (4096, 2048), 1.6
    center = P(*farm["center"])
    rng = random.Random(11)

    def at(gx, gy):
        x, y = P(gx, gy)
        return ((x - center[0] + 1280) * k, (y - center[1] + 640) * k)

    def blend(base, color, mask):
        base.paste(Image.new("RGB", big, color), (0, 0), mask)

    ground = Image.new("RGB", big, "#86B24A")
    blend(ground, "#6E9E3C", noise(big, 260, 1, 0, 255).point(lambda v: max(0, v - 110)))
    blend(ground, "#A9C75E", noise(big, 170, 2, 0, 255).point(lambda v: max(0, v - 130)))
    blend(ground, "#5F9036", noise(big, 28, 3, 0, 255).point(lambda v: max(0, v - 175)))

    def road_mask(width, wobble):
        mask = Image.new("L", big)
        d = ImageDraw.Draw(mask)
        for road in farm["roads"]:
            w = width * (1.0 if len(road) > 3 else .8)
            for a, b in zip(road, road[1:]):
                steps = max(2, round(math.dist(a, b) * 10))
                for s in range(steps + 1):
                    x, y = at(*lerp(a, b, s / steps))
                    r = w * k * rng.uniform(1 - wobble, 1 + wobble)
                    d.ellipse([x - r * 1.25, y - r * .62, x + r * 1.25, y + r * .62], fill=255)
        for x0, y0, x1, y1 in farm["fences"][2:]:
            d.polygon([at(x0, y0), at(x1, y0), at(x1, y1), at(x0, y1)], fill=150)
        return mask.filter(ImageFilter.GaussianBlur(5 * k))

    blend(ground, "#B99258", road_mask(62, .08))
    blend(ground, "#D9B77C", road_mask(52, .06))
    d = ImageDraw.Draw(ground)
    for road in farm["roads"][:2]:
        for side in (-.22, .22):
            pts = []
            for a, b in zip(road, road[1:]):
                flat = abs(b[0] - a[0]) > abs(b[1] - a[1])
                for s in range(20):
                    x, y = lerp(a, b, s / 20)
                    pts.append(at(x, y + side) if flat else at(x + side, y))
            d.line(pts, fill="#C39D63", width=round(9 * k), joint="curve")
            d.line([(x, y + 3 * k) for x, y in pts], fill="#E7CB94", width=round(3 * k), joint="curve")
    pixels = ground.load()
    for _ in range(15000):
        x, y = rng.randrange(12, big[0] - 12), rng.randrange(16, big[1] - 4)
        r, g, b = pixels[x, y]
        if g > r + 12:  # grass
            color = rng.choice(["#96C356", "#5E8F35", "#78A843", "#B4D06A"])
            for lean in (-4, 0, 4):
                d.line([(x, y), (x + lean, y - rng.uniform(6, 13))], fill=color, width=2)
            if rng.random() < .035:
                petal = rng.choice(["#FFFFFF", "#FFE066", "#F7A8C4"])
                for dx, dy in ((-4, 0), (4, 0), (0, -3), (0, 3)):
                    d.ellipse([x + dx - 3, y + dy - 3, x + dx + 3, y + dy + 3], fill=petal)
                d.ellipse([x - 2, y - 2, x + 2, y + 2], fill="#E8A420")
        elif rng.random() < .25:  # pebbles
            d.ellipse([x - 4, y - 2, x + 4, y + 3], fill=rng.choice(["#C9A66C", "#B08A54", "#E9D0A0"]))
    ground.resize((2048, 1024), Image.Resampling.LANCZOS).save(OUT / "ground.jpg", quality=88)
    print("ground: 2048x1024")


def write_font(name, size, weight, outline):
    """Plain letters can be tinted. Outlined letters are white with a dark edge."""
    font = ImageFont.truetype(str(FONT), size)
    font.set_variation_by_axes([weight])
    ascent, descent = font.getmetrics()
    width, height, pad = 512, 512, 5
    page, x, y = Image.new("RGBA", (width, height)), pad, pad
    row = ascent + descent + outline * 2
    chars = []
    for code in range(32, 127):
        char = chr(code)
        advance = round(font.getlength(char))
        x0, y0, x1, y1 = font.getbbox(char, stroke_width=outline)
        w, h = max(1, x1 - x0), max(1, y1 - y0)
        if x + w + pad > width:
            x, y = pad, y + row + pad
        if y + row + pad > height:
            raise SystemExit(f"Font {name} does not fit")
        glyph = Image.new("RGBA", (w, h))
        if code != 32:
            ImageDraw.Draw(glyph).text((-x0, -y0), char, font=font, fill="white", stroke_width=outline, stroke_fill=INK if outline else None)
        page.paste(glyph, (x, y))
        chars.append(f"char id={code} x={x} y={y} width={w} height={h} xoffset={x0} yoffset={y0} xadvance={advance} page=0 chnl=15")
        x += w + pad
    pma = Image.frombytes("RGBA", page.size, page.convert("RGBa").tobytes())
    pma.save(OUT / f"{name}.png", optimize=True)
    lines = [f'info face="Baloo Da 2" size={size} bold=0 italic=0 charset="" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=0,0',
             f"common lineHeight={ascent + descent} base={ascent} scaleW={width} scaleH={height} pages=1 packed=0",
             f'page id=0 file="{name}.png"', f"chars count={len(chars)}", *chars]
    (OUT / f"{name}.fnt").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(f"font {name}")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for label, scale in SCALES.items():
        write_atlas(label, scale)
    write_ground()
    write_font("text", 40, 700, 0)
    write_font("title", 36, 800, 3)


if __name__ == "__main__":
    main()
