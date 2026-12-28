"""Builds the farm images, icons, menus, ground and fonts.

Buildings, crops, animals and the top bar are cut from the owner's own
painting and stored in tools/parts. The rest is drawn by this script.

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
PARTS = ROOT / "tools/parts"
SCALES = {"1x": 1.0, "1.5x": 1.5}
PAGE_SIZES = [(1024, 1024), (2048, 1024), (2048, 2048), (4096, 2048)]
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


# Pictures made from the cut-out parts

# Ground point of each part, in pixels from its top-left corner. One pixel is one unit.
ANCHORS = json.loads((PARTS / "anchors.json").read_text(encoding="utf-8"))


def green(image):
    """Turns ripe yellow into young green."""
    alpha = image.getchannel("A")
    h, s, v = image.convert("RGB").convert("HSV").split()
    h = h.point(lambda x: 58 + (x - 28) // 4 if x < 56 else x)
    result = Image.merge("HSV", (h, s, v)).convert("RGB")
    result.putalpha(alpha)
    return result


def young_wheat(image):
    alpha = image.getchannel("A")
    h, s, v = green(image).convert("RGB").convert("HSV").split()
    result = Image.merge("HSV", (h.point(lambda x: x - 8 if 56 < x < 66 else x), s.point(lambda x: x * 9 // 10), v.point(lambda x: x * 3 // 4))).convert("RGB")
    result.putalpha(alpha)
    return result


def no_tassel(image):
    """The same corn plant with only leaves at the top."""
    alpha = image.getchannel("A")
    alpha.paste(0, (0, 0, image.width, 25))
    result = image.copy()
    result.putalpha(alpha)
    return result


class Collage:
    """Parts placed on a canvas whose origin is the ground point. x goes right, y goes down."""

    def __init__(self, scale, left, right, top, bottom):
        self.k, self.ox, self.oy = scale, left, top
        self.image = Image.new("RGBA", (round((left + right) * scale), round((top + bottom) * scale)))
        self.anchor = (left, bottom)
        self.rng = random.Random(7)
        self.scaled = {}

    def paste(self, image, x, y):
        layer = Image.new("RGBA", self.image.size)
        layer.paste(image, (round((x + self.ox) * self.k), round((y + self.oy) * self.k)))
        self.image = Image.alpha_composite(self.image, layer)

    def put(self, name, x=0.0, y=0.0, size=1.0, flip=False, angle=0, change=None):
        """Puts the ground point of a part at x, y. A positive angle leans it forward (right)."""
        key = (name, size, flip, angle, change)
        if key not in self.scaled:
            part = Image.open(PARTS / f"{name}.png").convert("RGBA")
            ax, ay = ANCHORS[name]
            if change:
                part = change(part)
            if flip:
                part, ax = part.transpose(Image.Transpose.FLIP_LEFT_RIGHT), part.width - ax
            if angle:
                # Extra room, so nothing is cut off while turning around the ground point.
                room = max(part.size)
                wide = Image.new("RGBA", (part.width + room * 2, part.height + room * 2))
                wide.paste(part, (room, room))
                ax, ay = ax + room, ay + room
                part = wide.rotate(-angle, Image.Resampling.BICUBIC, center=(ax, ay))
            k = size * self.k
            small = part.convert("RGBa").resize((max(1, round(part.width * k)), max(1, round(part.height * k))), Image.Resampling.LANCZOS)
            part = small.convert("RGBA")
            if k > 1.1:
                part = part.filter(ImageFilter.UnsharpMask(1.2, 60, 2))
            self.scaled[key] = (part, ax * size, ay * size)
        part, ax, ay = self.scaled[key]
        self.paste(part, x - ax, y - ay)

    def shadow(self, x, y, rx, ry, strength=80):
        layer = Image.new("L", self.image.size)
        ImageDraw.Draw(layer).ellipse([(x - rx + self.ox) * self.k, (y - ry + self.oy) * self.k,
                                       (x + rx + self.ox) * self.k, (y + ry + self.oy) * self.k], fill=strength)
        dark = Image.new("RGBA", self.image.size, SHADOW[:3])
        dark.putalpha(layer.filter(ImageFilter.GaussianBlur(min(rx, ry) * .22 * self.k)))
        self.image = Image.alpha_composite(self.image, dark)

    def finish(self):
        return Image.frombytes("RGBA", self.image.size, self.image.convert("RGBa").tobytes())


def corn(c, size, looks):
    for x, y in spots(c, 0.35, 0.88):
        c.shadow(x + 3, y, 15 * size, 6 * size, 120)
        c.put("corn_plant", x, y + 1, round(size * c.rng.choice([.92, 1, 1.07]), 3), c.rng.random() < .5, change=c.rng.choice(looks))


def corn_mid(c):
    corn(c, 0.56, [green])


def corn_ripe(c):
    corn(c, 0.95, [None, no_tassel, no_tassel])


def wheat_ripe(c, change=None):
    # The painted block is narrower than a plot, so two stand behind each other.
    for gx, gy in ((-.4, 0), (.4, 0)):
        x, y = P(gx, gy)
        c.put("wheat_block", x, y - 2, 1.03, change=change)


def wheat_mid(c):
    """Young wheat is lower: the block sinks and the part under the ground is cut off."""
    wheat_ripe(c, young_wheat)
    sunk = Image.new("RGBA", c.image.size)
    sunk.paste(c.image, (0, round(17 * c.k)))
    ground = Image.new("L", c.image.size)
    edge = [P(-1, .92), P(.98, .92), P(.98, -1)]
    line = [(edge[0][0], -999), *edge, (edge[2][0], -999)]
    ImageDraw.Draw(ground).polygon([((x + c.ox) * c.k, (y + c.oy) * c.k) for x, y in line], fill=255)
    sunk.putalpha(ImageChops.multiply(sunk.getchannel("A"), ground.filter(ImageFilter.GaussianBlur(1.5 * c.k))))
    c.image = sunk


def fence(c, along_x):
    """One tile of fence: the painted rails bent to the slope of the grid, and a post at each end."""
    a, b = (P(-.5, 0), P(.5, 0)) if along_x else (P(0, .5), P(0, -.5))
    c.shadow(0, 2, 34, 6, 50)
    slope = (b[1] - a[1]) / (b[0] - a[0])
    for name, rows, z in (("rail_bottom", 7, 14), ("rail_top", 9, 28)):
        rail = Image.open(PARTS / f"{name}.png").convert("RGBA")
        k = c.k * 4  # bent at four times the size, so the edges come out smooth
        rail = rail.crop((0, 0, rail.width, rows)).resize((round(64 * k), round(rows * k)), Image.Resampling.LANCZOS)
        ImageDraw.Draw(rail).rectangle([0, rail.height - round(k), rail.width, rail.height], fill=(66, 40, 25, 255))
        bent = Image.new("RGBA", (rail.width, round((rows + 33) * k)))
        for x in range(rail.width):
            down = x / k * slope + (32 if slope < 0 else 0)
            bent.paste(rail.crop((x, 0, x + 1, rail.height)), (x, round(down * k)))
        bent = bent.convert("RGBa").resize((round(64 * c.k), round((rows + 33) * c.k)), Image.Resampling.BOX).convert("RGBA")
        c.paste(bent, a[0], min(a[1], b[1]) - z)
    for x, y in sorted((a, b), key=lambda p: p[1]):
        c.put("fence_post", x, y + 2)


def sunflowers(c):
    c.shadow(0, 0, 40, 12)
    for x, y, size, flip in ((-24, -8, 1.1, False), (4, -11, 1.25, True), (27, -5, 1.05, False), (-11, 3, .95, True), (15, 5, 1, False)):
        c.put("sunflower", x, y, size, flip)


def chicken(c, breed, frame):
    c.shadow(0, 0, 13, 5)
    lift, angle = ((0, 0), (-1.5, 5), (-1.5, -5), (0, 0))[frame]
    if frame < 3:
        c.put(f"{breed}_stand", 0, lift, 1.12, angle=angle)
    elif breed == "leghorn":
        c.put("leghorn_peck", 0, 0, 1.12)
    else:
        c.put(f"{breed}_stand", 0, -1, 1.12, angle=32)


def single(c, name, shadow, size):
    if shadow:
        c.shadow(*shadow)
    c.put(name, 0, 0, size)


# Fields

def patch(c, base, dark, light, rows):
    """Bare ground for one field plot, two tiles wide, with soft uneven edges."""
    rng, e, steps = c.rng, 0.96, 14
    corners = [(-e, -e), (e, -e), (e, e), (-e, e)]
    points = []
    for i in range(4):
        for s in range(steps):
            x, y = lerp(corners[i], corners[(i + 1) % 4], s / steps)
            points.append(P(x + rng.uniform(-.035, .035), y + rng.uniform(-.035, .035)))
    c.poly(base, points)
    paint = Image.new("RGBA", c.body.size, base)
    d = ImageDraw.Draw(paint)
    for _ in range(150):  # broad brush marks along the rows
        gx, gy, length = rng.uniform(-1, 1), rng.uniform(-1, 1), rng.uniform(.1, .32)
        color = (*mix(base, rng.choice([dark, light]), rng.uniform(.3, .75)), 255)
        d.line([c.at(P(gx, gy - length)), c.at(P(gx + rng.uniform(-.04, .04), gy + length))], fill=color, width=round(rng.uniform(3, 8) * c.k))
    if rows:
        for i in range(6):
            t = -.8 + i * .32
            for color, shift, width in ((dark, .06, 7), (light, -.05, 4)):
                line = [c.at(P(t + shift + rng.uniform(-.02, .02), -.95 + j * .19)) for j in range(11)]
                d.line(line, fill=(*mix(base, color, .85), 255), width=round(width * c.k), joint="curve")
    paint = paint.filter(ImageFilter.GaussianBlur(1.6 * c.k))
    d = ImageDraw.Draw(paint)
    for _ in range(70):  # crumbs
        x, y = c.at(P(rng.uniform(-.92, .92), rng.uniform(-.92, .92)))
        r = rng.uniform(.8, 2) * c.k
        d.ellipse([x - r, y - r * .6, x + r, y + r * .6], fill=(*mix(base, rng.choice([dark, light]), .8), 255))
    paint.putalpha(c.body.getchannel("A").filter(ImageFilter.GaussianBlur(1.8 * c.k)))
    c.body = paint
    c.d = ImageDraw.Draw(c.body)


def soil_wild(c):
    patch(c, "#A8925A", "#8C7848", "#BBA66C", False)
    for _ in range(60):
        x, y = P(c.rng.uniform(-.88, .88), c.rng.uniform(-.88, .88))
        for lean in (-4, -1, 2, 5):
            c.line(c.rng.choice(["#7F9433", "#97AB40", "#667E2A", "#AFBE55"]), 1.4, (x, y), (x + lean, y - c.rng.uniform(5, 10)))


def soil_plowed(c):
    patch(c, "#83553A", "#5F3A28", "#A3714D", True)


def soil_wet(c):
    patch(c, "#5F3D2D", "#40271C", "#7A5340", True)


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


def loaf(c, x, y, s=1.0):
    c.oval("#D58A3C", x, y, 9 * s, 5.5 * s, INK, 1.1)
    c.oval("#EDB565", x - 1 * s, y - 1.5 * s, 6 * s, 2.6 * s)
    for dx in (-3.5, 0.5, 4.5):
        c.line("#A8622A", 1.1 * s, (x + dx * s, y - 4 * s), (x + (dx - 1.5) * s, y + 1 * s))


# Icons, drawn on a 64 x 64 square with the origin in the middle

def icon_wheat(c):
    for lean in (-15, 15, 0):
        foot, neck = (lean * -.35, 27), (lean * .8, -2)
        c.line(INK, 4.6, foot, neck)
        c.line("#C58F2C", 2.6, foot, neck)
        ux, uy = lean / 34, -1  # the way the ear points
        for i in range(5):
            x, y = neck[0] + ux * i * 5, neck[1] + uy * i * 5
            for side in (-1, 1):
                tip = (x + ux * 9 + side * 7, y - 9)
                c.poly("#F7D36B" if side < 0 else "#E0A530", [(x, y + 2), (x + side * 6.5, y - 2), tip, (x + ux * 6 + side, y - 6)], "#A8701E", .9)
        x, y = neck[0] + ux * 25, neck[1] - 25
        c.poly("#FBE08B", [(x - 3, y + 2), (x + ux * 6, y - 5), (x + 3, y + 2)], "#A8701E", .9)
    c.line(INK, 7, (-7, 13), (7, 13))
    c.line("#C04A38", 4.4, (-6, 13), (6, 13))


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


def icon_star(c):
    c.poly("#FFD23F", [((24 if i % 2 == 0 else 11) * math.sin(i / 10 * math.tau), -(24 if i % 2 == 0 else 11) * math.cos(i / 10 * math.tau)) for i in range(10)])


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
    "ui_paper": (40, 11, ("#C98B52", "#8A5A33"), ("#FFF4DA", "#F3DDB0"), 18),
    "ui_card": (24, 2.5, ("#E3C691", "#CFA968"), ("#FFFAEC", "#FBEBC8"), 10),
    "ui_slot": (30, 5, ("#C98B52", "#8A5A33"), ("#F6DFB0", "#E2BF85"), 13),
    "ui_slot_on": (30, 5, ("#FFE27A", "#F2A72E"), ("#FFF6D5", "#FFE3A0"), 13),
    "ui_green": (26, 4, ("#A6DC5F", "#4E8F2B"), ("#7CC242", "#5BA232"), 12),
    "ui_grey": (26, 4, ("#C9C0B2", "#8D8478"), ("#ADA497", "#968D80"), 12),
    "ui_red": (26, 4, ("#F09A78", "#A8432E"), ("#DE6548", "#C24F36"), 12),
    "ui_bar": (12, 0, ("#3F2415", "#5B3822"), None, 9),
}


def alone(build, name, shadow, size=1.0):
    """One part as its own image, with room for its shadow."""
    width, height = Image.open(PARTS / f"{name}.png").size
    ax, ay = ANCHORS[name]
    sides = [math.ceil(side * size) + 2 for side in (ax, width - ax, ay, height - ay)]
    if shadow:
        x, y, rx, ry = shadow
        sides = [max(a, math.ceil(b)) for a, b in zip(sides, (rx * 1.2 - x, rx * 1.2 + x, ry * 1.2 - y, ry * 1.2 + y))]
    build(name, single, *sides, name, shadow, size)


def picture(result, scale, name, part, size):
    """A part for menus: no empty space around it, because nine-patches use the very corners."""
    image = Image.open(PARTS / f"{part}.png").convert("RGBA")
    k = size * scale
    small = image.convert("RGBa").resize((round(image.width * k), round(image.height * k)), Image.Resampling.LANCZOS)
    result[name] = (Image.frombytes("RGBA", small.size, small.tobytes()), (0, 0))


def images(scale):
    result = {}

    def add(name, paint, left, right, top, bottom, *args, **finish):
        art = Art(scale, left, right, top, bottom)
        paint(art, *args)
        result[name] = (art.finish(**finish), art.anchor)

    for paint in (soil_wild, soil_plowed, soil_wet):
        add(paint.__name__, paint, 132, 132, 72, 68, outline=0)
    add("sprout", sprout, 140, 140, 80, 68, outline=1.1)

    def build(name, paint, left, right, top, bottom, *args):
        art = Collage(scale, left, right, top, bottom)
        paint(art, *args)
        result[name] = (art.finish(), art.anchor)

    for paint, top in ((wheat_mid, 110), (wheat_ripe, 124), (corn_mid, 110), (corn_ripe, 156)):
        build(paint.__name__, paint, 142, 142, top, 70)
    build("fence_x", fence, 40, 40, 56, 24, True)
    build("fence_y", fence, 40, 40, 56, 24, False)
    build("sunflowers", sunflowers, 48, 48, 96, 20)
    for breed in ("leghorn", "rhode_island_red"):
        for frame_index in range(4):
            build(f"{breed}_{frame_index}", chicken, 32, 34, 50, 12, breed, frame_index)
    for name in ("feed_mill", "bakery", "barn", "market", "coop", "hen_house"):
        alone(build, name, None)
    for name, shadow in (("tree", (0, 2, 50, 20)), ("bush", (0, -4, 58, 14)), ("hay", (2, 0, 40, 16)), ("trough", (0, 2, 34, 14)),
                         ("tractor", (4, 0, 86, 26)), ("truck", (2, 2, 82, 26)), ("farmer_man", (2, 0, 18, 7)),
                         ("farmer_woman", (2, 0, 16, 6)), ("crates", (0, 4, 44, 16)), ("rooster", (0, 0, 16, 6)), ("chick", (0, 0, 9, 4))):
        alone(build, name, shadow, .8 if name == "bush" else 1.0)
    for name, part, size in (("icon_coin", "hud_coin", 1.1), ("icon_gem", "hud_gem", 1), ("icon_poultry_feed", "sack", 1.6), ("ui_shield", "hud_shield", 1),
                             ("ui_wood", "hud_panel", 1), ("ui_button", "hud_button", 1), ("ui_gear", "hud_gear", 1), ("ui_fill", "hud_fill", 1)):
        picture(result, scale, name, part, size)
    picture(result, scale, "icon_barn", "barn", .3)
    for paint in (icon_wheat, icon_corn, icon_egg, icon_bread, icon_muffin, icon_plow,
                  icon_water, icon_harvest, icon_drop, icon_lock, icon_star):
        name = {"icon_muffin": "icon_corn_muffin"}.get(paint.__name__, paint.__name__)
        add(name, paint, 32, 32, 32, 32, outline=1.3)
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

    def road_mask(width, wobble, yard):
        mask = Image.new("L", big)
        d = ImageDraw.Draw(mask)
        for road in farm["roads"]:
            w = width * (1.0 if len(road) > 3 else .8)
            for a, b in zip(road, road[1:]):
                steps = max(2, round(math.dist(a, b) * 6))
                for s in range(steps + 1):
                    x, y = at(*lerp(a, b, s / steps))
                    r = w * k * rng.uniform(1 - wobble, 1 + wobble)
                    d.ellipse([x - r * 1.25, y - r * .62, x + r * 1.25, y + r * .62], fill=255)
        x0, y0, x1, y1 = farm["yard"]
        x, y = at((x0 + x1) / 2, (y0 + y1) / 2)
        r = (x1 - x0 + y1 - y0) / 4 * 90 * k * yard
        for _ in range(26):
            dx, dy = rng.uniform(-.3, .3) * r, rng.uniform(-.15, .15) * r
            d.ellipse([x + dx - r * .8, y + dy - r * .4, x + dx + r * .8, y + dy + r * .4], fill=255)
        return mask

    def brush(image, count, colors, length, width, blur):
        """Soft strokes that follow the grid, like a wide brush."""
        layer, mask = Image.new("RGB", big), Image.new("L", big)
        dl, dm = ImageDraw.Draw(layer), ImageDraw.Draw(mask)
        for _ in range(count):
            x, y = rng.uniform(0, big[0]), rng.uniform(0, big[1])
            slope = rng.choice([-.5, .5]) + rng.uniform(-.14, .14)
            half, bow = rng.uniform(.4, 1) * length, rng.uniform(-.12, .12) * length
            line = [(x + half * t, y + half * t * slope + bow * (1 - t * t)) for t in (-1, -.6, -.2, .2, .6, 1)]
            w = max(1, round(rng.uniform(.5, 1) * width))
            dl.line(line, fill=rng.choice(colors), width=w + 14, joint="curve")
            dm.line(line, fill=rng.randrange(60, 170), width=w, joint="curve")
        mask = mask.filter(ImageFilter.GaussianBlur(blur))
        image.paste(layer.filter(ImageFilter.BoxBlur(blur)), (0, 0), mask)

    # Grass
    ground = Image.new("RGB", big, "#93A441")
    blend(ground, "#788D34", noise(big, 300, 1, 0, 255).point(lambda v: max(0, v - 105)))
    blend(ground, "#AFB850", noise(big, 190, 2, 0, 255).point(lambda v: max(0, v - 125)))
    brush(ground, 9000, ["#839739", "#A3B14B", "#768B33", "#9AAA45"], 34, 12, 9)

    # Roads: a shaded rim, then sand with soft wheel marks
    wide = road_mask(60, .26, 1.05)
    soft = wide.filter(ImageFilter.GaussianBlur(5 * k)).point(lambda v: max(0, min(255, (v - 88) * 4)))
    blend(ground, "#64792C", wide.filter(ImageFilter.GaussianBlur(9 * k)).point(lambda v: v * 2 // 3))
    blend(ground, "#B08A55", soft)
    inner = wide.filter(ImageFilter.GaussianBlur(7 * k)).point(lambda v: max(0, min(255, (v - 150) * 4)))
    sand = Image.new("RGB", big, "#D9B87C")
    blend(sand, "#E4C88F", noise(big, 220, 5, 0, 255).point(lambda v: max(0, v - 110)))
    blend(sand, "#C9A468", noise(big, 150, 6, 0, 255).point(lambda v: max(0, v - 140)))
    brush(sand, 3000, ["#C7A166", "#E6CB94", "#BE975C", "#DFC189"], 90, 14, 5)
    brush(sand, 1500, ["#B58D55", "#EDD6A4"], 60, 6, 2.5)
    ground.paste(sand, (0, 0), inner)
    d = ImageDraw.Draw(ground)
    for road in farm["roads"][:2]:
        for side in (-.2, .2):
            pts = []
            for a, b in zip(road, road[1:]):
                flat = abs(b[0] - a[0]) > abs(b[1] - a[1])
                for s in range(20):
                    x, y = lerp(a, b, s / 20)
                    pts.append(at(x, y + side) if flat else at(x + side, y))
            for n in range(0, len(pts) - 6, 7):  # broken wheel marks
                if rng.random() < .75:
                    d.line(pts[n:n + rng.randrange(4, 8)], fill=rng.choice(["#C49D62", "#BF985E"]), width=round(rng.uniform(4, 7) * k), joint="curve")
    ground = Image.composite(ground.filter(ImageFilter.GaussianBlur(3)), ground, inner)

    # Blades of grass, thick along the roads, and a few flowers
    d = ImageDraw.Draw(ground)
    road, edge = soft.load(), wide.filter(ImageFilter.GaussianBlur(14 * k)).load()
    for y in sorted(rng.randrange(16, big[1] - 4) for _ in range(46000)):
        x = rng.randrange(12, big[0] - 12)
        if road[x, y] > 170:
            if rng.random() < .05:
                r = rng.uniform(1.5, 4)
                d.ellipse([x - r, y - r * .6, x + r, y + r * .6], fill=rng.choice(["#C4A06A", "#B08A58", "#EAD3A3"]))
            continue
        near = edge[x, y] > 45
        if not near and rng.random() < .62:
            continue
        for lean in (-5, -1, 3, 6):
            color = rng.choice(["#7B9231", "#A0AF46", "#667D2B", "#B5BF5A"] if near else ["#83973A", "#A2B04B", "#788D34"])
            d.line([(x + lean * .4, y), (x + lean, y - rng.uniform(6, 13))], fill=color, width=2)
        if not near and rng.random() < .012:
            petal = rng.choice(["#FFFFFF", "#FFFFFF", "#FFE066", "#E9A9D0"])
            for _ in range(rng.randrange(2, 5)):
                fx, fy = x + rng.uniform(-16, 16), y + rng.uniform(-9, 9)
                for dx, dy in ((-3, 0), (3, 0), (0, -2.4), (0, 2.4)):
                    d.ellipse([fx + dx - 2.6, fy + dy - 2.2, fx + dx + 2.6, fy + dy + 2.2], fill=petal)
                d.ellipse([fx - 1.6, fy - 1.4, fx + 1.6, fy + 1.4], fill="#E8A420")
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
