"""Builds the farm images, icons, menus, ground and fonts.

Buildings, crops, animals and the top bar are cut from the owner's own
painting and stored in tools/parts. The rest is drawn by this script.

Needs Python 3, Pillow and NumPy (pip install pillow numpy). The 3D icons come from
tools/render_icons.py. Run from anywhere:
    python tools/generate_farm_art.py

One farm tile is 128 x 64 units on screen. Each image gets an "anchor" in the
atlas: the ground point, in units from its bottom-left corner. Colours are
saved with premultiplied alpha, so mipmaps keep clean edges.
"""
import json
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

from generate_placeholder_art import PADDING, SMOOTH, pack

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "android/src/main/assets"
OUT = ASSETS / "farm"
FONT = ROOT / "tools/fonts/BalooDa2.ttf"
PARTS = ROOT / "tools/parts"
SCALES = {"1x": 1.0, "1.5x": 1.5}
PAGE_SIZES = [(2048, 1024), (2048, 2048), (4096, 2048)]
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

# Ground point of each part, in units from its top-left corner. Two pixels are one unit.
DETAIL = 2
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
    alpha.paste(0, (0, 0, image.width, 25 * DETAIL))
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
            ax, ay = (a * DETAIL for a in ANCHORS[name])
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
            k = size * self.k / DETAIL
            small = part.convert("RGBa").resize((max(1, round(part.width * k)), max(1, round(part.height * k))), Image.Resampling.LANCZOS)
            part = small.convert("RGBA")
            self.scaled[key] = (part, ax * size / DETAIL, ay * size / DETAIL)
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
    slope = (b[1] - a[1]) / (b[0] - a[0])
    for name, rows, z in (("rail_bottom", 7, 14), ("rail_top", 9, 28)):
        rail = Image.open(PARTS / f"{name}.png").convert("RGBA")
        k = c.k * 4  # bent at four times the size, so the edges come out smooth
        rail = rail.crop((0, 0, rail.width, rows * DETAIL)).resize((round(64 * k), round(rows * k)), Image.Resampling.LANCZOS)
        ImageDraw.Draw(rail).rectangle([0, rail.height - round(k), rail.width, rail.height], fill=(66, 40, 25, 255))
        bent = Image.new("RGBA", (rail.width, round((rows + 33) * k)))
        for x in range(rail.width):
            down = x / k * slope + (32 if slope < 0 else 0)
            bent.paste(rail.crop((x, 0, x + 1, rail.height)), (x, round(down * k)))
        bent = bent.convert("RGBa").resize((round(64 * c.k), round((rows + 33) * c.k)), Image.Resampling.BOX).convert("RGBA")
        c.paste(bent, a[0], min(a[1], b[1]) - z)
    for x, y in sorted((a, b), key=lambda p: p[1]):
        c.put("fence_post", x, y + 2)


class Leaves:
    """Trees, bushes and flowers: thousands of small leaves lit from the upper left."""

    def __init__(self, scale, left, right, top, bottom, seed):
        self.k, self.ox, self.oy = scale * 4, left, top
        self.size = (round((left + right) * scale), round((top + bottom) * scale))
        self.image = Image.new("RGBA", (self.size[0] * 4, self.size[1] * 4))
        self.d = ImageDraw.Draw(self.image)
        self.rng = random.Random(seed)
        self.anchor = (left, bottom)

    def at(self, x, y):
        return ((x + self.ox) * self.k, (y + self.oy) * self.k)

    def leaf(self, x, y, angle, size, color, wide=.42):
        dx, dy = math.cos(angle) * size, math.sin(angle) * size
        nx, ny = -dy * wide, dx * wide
        self.d.polygon([self.at(x - dx, y - dy), self.at(x - dx * .2 + nx, y - dy * .2 + ny), self.at(x + dx, y + dy),
                        self.at(x - dx * .2 - nx, y - dy * .2 - ny)], fill=color)

    def crown(self, blobs, colors, leaf=2.7, density=1.0):
        """blobs are balls: x, y, radius, from back to front. colors go from shade to light."""
        rng = self.rng
        low, high = min(y - r for _, y, r in blobs), max(y + r for _, y, r in blobs)
        for bx, by, br in blobs:
            self.d.ellipse([*self.at(bx - br * .93, by - br * .84), *self.at(bx + br * .93, by + br * .84)], fill=colors[0])
            spots = []
            for _ in range(round(br * br * 1.9 * density)):
                a, t = rng.random() * math.tau, rng.random() ** .5
                x, y = t * math.cos(a), t * math.sin(a)
                spots.append((math.sqrt(max(0, 1 - t * t)) + rng.uniform(-.1, .1), x, y))
            for z, x, y in sorted(spots):  # the nearest leaves come last
                light = -.50 * x - .66 * y + .42 * z  # this ball
                light = light * .62 + .52 * (1 - (by + y * br - low) / (high - low)) - .08 + rng.gauss(0, .10)
                shade = max(0.0, min(.999, light)) * (len(colors) - 1)
                color = mix(colors[int(shade)], colors[int(shade) + 1], shade % 1)
                angle = math.atan2(y, x) + rng.uniform(-.9, .9)
                self.leaf(bx + x * br * 1.04, by + y * br * .92, angle, leaf * rng.uniform(.75, 1.25), color)

    def finish(self, outline=.7):
        alpha = self.image.getchannel("A")
        dark = Image.new("RGBA", self.image.size, (33, 48, 18, 255))
        dark.putalpha(alpha.filter(ImageFilter.GaussianBlur(outline * self.k * .8)).point(lambda a: min(255, max(0, (a - 40) * 6))))
        dark.alpha_composite(self.image)
        small = dark.convert("RGBa").resize(self.size, Image.Resampling.BOX)
        return Image.frombytes("RGBA", self.size, small.tobytes())


GREENS = {
    "oak": ["#1E3B14", "#2F5A1C", "#467C26", "#6A9F32", "#93BE45", "#C3DC6B"],
    "lime": ["#27461A", "#3E6B22", "#5C8F2E", "#82B13C", "#ABCD52", "#D6E87E"],
    "deep": ["#16331A", "#234F22", "#346D2A", "#4F8D36", "#78AE48", "#A9CF68"],
}


def tree(c, kind, blobs, fruit=None):
    d, rng = c.d, c.rng
    # Trunk with roots, bark lines and two branches
    for color, w in (("#3A2415", 1.0), ("#6B4527", .82)):
        for points, width in (([(0, 2), (-1, -30), (1, -70)], 15 * w), ([(-1, -40), (-19, -72)], 8 * w), ([(1, -44), (20, -76)], 8 * w),
                              ([(-3, -8), (-12, 3)], 7 * w), ([(3, -8), (12, 4)], 7 * w)):
            d.line([c.at(*q) for q in points], fill=color, width=round(width * c.k), joint="curve")
    for x, color in ((-4, "#95683D"), (-1.5, "#7E5530"), (2.5, "#4F311B"), (4.5, "#442916")):
        d.line([c.at(x, 1), c.at(x * .8 - 1, -30), c.at(x * .7, -66)], fill=color, width=round(1.4 * c.k), joint="curve")
    c.crown(blobs, GREENS[kind])
    if fruit:
        for _ in range(17):
            bx, by, br = rng.choice(blobs[2:])
            x, y = bx + rng.uniform(-.7, .7) * br, by + rng.uniform(-.55, .75) * br
            d.ellipse([*c.at(x - 3.6, y - 3.4), *c.at(x + 3.6, y + 3.8)], fill="#6E1712")
            d.ellipse([*c.at(x - 3, y - 2.9), *c.at(x + 3, y + 3.1)], fill=fruit)
            d.ellipse([*c.at(x - 1.9, y - 1.9), *c.at(x - .4, y - .5)], fill="#FFC9B0")


TREES = {
    "tree": ("oak", [(-30, -84, 27), (31, -88, 27), (2, -78, 30), (-22, -114, 27), (24, -118, 26), (1, -138, 26), (-1, -106, 28)], None),
    "tree_b": ("lime", [(-24, -78, 24), (26, -80, 25), (-32, -104, 22), (30, -110, 24), (-8, -132, 28), (16, -142, 20), (-2, -96, 30)], None),
    "tree_c": ("deep", [(-26, -80, 25), (27, -78, 24), (-20, -108, 25), (24, -108, 25), (2, -126, 25), (1, -90, 30)], "#E2402E"),
}


def bush(c, kind, flower):
    c.crown([(-21, -13, 16), (20, -12, 16), (-8, -23, 17), (11, -21, 17), (0, -11, 17)], GREENS[kind], 2.5, 1.2)
    if flower:
        for _ in range(15):
            a, t = c.rng.random() * math.tau, c.rng.random() ** .5
            blossom(c, 30 * t * math.cos(a), -17 + 13 * t * math.sin(a), 2.5, flower)


def blossom(c, x, y, size, color, heart="#F6B21F"):
    for i in range(5):
        a = i / 5 * math.tau + .3
        px, py = x + size * .75 * math.cos(a), y + size * .62 * math.sin(a)
        r = size * .62
        c.d.ellipse([*c.at(px - r, py - r * .85), *c.at(px + r, py + r * .85)], fill=color if i % 2 else mix(color, "#FFFFFF", .35))
    r = size * .42
    c.d.ellipse([*c.at(x - r, y - r), *c.at(x + r, y + r)], fill=heart)


def flowers(c, colors):
    rng = c.rng
    for _ in range(46):
        x, y = rng.uniform(-21, 21), rng.uniform(-4, 5)
        c.leaf(x + rng.uniform(-3, 3), y - 6, -math.pi / 2 + rng.uniform(-.6, .6), rng.uniform(5, 9), rng.choice(["#3F7324", "#5C9632", "#7DB644", "#2F5A1C"]), .16)
    for x, y in sorted(((rng.uniform(-21, 21), rng.uniform(-21, -7)) for _ in range(13)), key=lambda q: q[1]):
        blossom(c, x, y, rng.uniform(3.2, 4.2), rng.choice(colors))


def tuft(c):
    for i in range(26):
        x = c.rng.uniform(-10, 10)
        c.leaf(x, -7, -math.pi / 2 + x * .05 + c.rng.uniform(-.25, .25), c.rng.uniform(6, 11), c.rng.choice(["#5F8A2B", "#7FA63A", "#A4C452", "#4B7324"]), .13)


def sunflowers(c):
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
        c.shadow(*shadow)  # only for things that move: the rest have theirs in the ground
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


# Signs and menus

def puff(scale, size, blobs, color, strength):
    """A soft cloud made of round blobs."""
    n = round(size * scale)
    y, x = np.mgrid[0:n, 0:n] / n * 2 - 1
    total = sum(np.exp(-((x - bx) ** 2 + (y - by) ** 2) / (r * r)) * s for bx, by, r, s in blobs)
    edge = np.clip((1 - np.maximum(abs(x), abs(y))) * 5, 0, 1)
    alpha = np.clip(total, 0, 1) * edge * strength
    pixels = np.dstack([alpha * c for c in rgb(color)] + [alpha * 255])
    return Image.fromarray((pixels + .5).astype(np.uint8), "RGBA")


def butterfly(c, wing, tip):
    for side in (-1, 1):
        c.oval(tip, side * 5.2, -3.6, 5, 4.6)
        c.oval(wing, side * 4.6, -3.2, 3.9, 3.6)
        c.oval(tip, side * 3.8, 3.4, 3.6, 3.8)
        c.oval(wing, side * 3.5, 3.0, 2.6, 2.8)
        c.oval("#FFFFFF", side * 6.4, -4.6, 1, 1)
    c.line("#3A2415", 1.7, (0, -5), (0, 5.5))


def leaf_fall(c):
    c.poly("#C9D24A", [(-5, 1), (0, -3), (6, 0), (0, 3)])
    c.line("#8A9A2C", .7, (-5, 1), (5, 0))


def logo(scale):
    """The game's name as thick golden letters."""
    k = scale * 2
    w, h = round(760 * k), round(210 * k)
    font = ImageFont.truetype(str(FONT), round(116 * k))
    font.set_variation_by_axes([800])
    place = (w / 2, h * .50)
    def letters(stroke, dy=0):
        mask = Image.new("L", (w, h))
        ImageDraw.Draw(mask).text((place[0], place[1] + dy * k), "Meadow Farm", font=font, fill=255, anchor="mm", stroke_width=round(stroke * k))
        return mask
    page = Image.new("RGBA", (w, h))
    def lay(color, mask):
        layer = Image.new("RGBA", (w, h), color)
        layer.putalpha(mask)
        page.alpha_composite(layer)
    lay((20, 30, 8, 255), letters(13, 12).filter(ImageFilter.GaussianBlur(6 * k)).point(lambda a: a * 5 // 9))
    for dy in range(12, 0, -1):
        lay((52, 30, 14, 255), letters(12, dy))
    lay((92, 54, 24, 255), letters(12))
    lay((255, 250, 232, 255), letters(6))
    for dy in range(6, 0, -1):
        lay((176, 92, 12, 255), letters(0, dy))
    face = letters(0)
    y = np.linspace(0, 1, h)[:, None, None]
    t = np.clip((y - .24) / .5, 0, 1)
    fill = (1 - t) * np.array([255, 236, 120]) + t * np.array([247, 150, 24])
    fill = np.broadcast_to(fill, (h, w, 3)).astype(np.uint8)
    golden = Image.fromarray(fill, "RGB").convert("RGBA")
    golden.putalpha(face)
    page.alpha_composite(golden)
    shine = ImageChops.subtract(face, letters(0, 4))
    lay((255, 252, 220, 255), shine.point(lambda a: a * 4 // 5))
    small = page.convert("RGBa").resize((round(760 * scale), round(210 * scale)), Image.Resampling.LANCZOS)
    return Image.frombytes("RGBA", small.size, small.tobytes())


def bubble(c):
    c.poly("#FFF8E6", [(-6, -8), (6, -8), (0, 1)])
    c.oval("#FFF8E6", 0, -26, 21, 21)


# Menus: stretched as nine-patches, so corners keep their shape

def frame(c, half, border, outer, inner, radius, gloss=False):
    c.rounded(-half, -half, half, half, radius, INK, INK)
    c.rounded(-half + 1.5, -half + 1.5, half - 1.5, half - 1.5, radius - 1.5, *outer)
    if inner:
        c.rounded(-half + border, -half + border, half - border, half - border, max(3, radius - border), INK, INK)
        c.rounded(-half + border + 1.2, -half + border + 1.2, half - border - 1.2, half - border - 1.2, max(3, radius - border - 1), *inner)
        if gloss:  # a bright upper half and a lit rim make buttons look rounded
            c.rounded(-half + border + 2.4, -half + border + 2.4, half - border - 2.4, -1, max(3, radius - border - 2), mix(inner[0], "#FFFFFF", .42), mix(inner[0], "#FFFFFF", .12))


NINE = {
    "ui_paper": (40, 11, ("#C98B52", "#8A5A33"), ("#FFF4DA", "#F3DDB0"), 18),
    "ui_card": (24, 2.5, ("#E3C691", "#CFA968"), ("#FFFAEC", "#FBEBC8"), 10),
    "ui_slot": (30, 5, ("#C98B52", "#8A5A33"), ("#F6DFB0", "#E2BF85"), 13),
    "ui_slot_on": (30, 5, ("#FFE27A", "#F2A72E"), ("#FFF6D5", "#FFE3A0"), 13),
    "ui_green": (26, 4, ("#A6DC5F", "#4E8F2B"), ("#7CC242", "#5BA232"), 12, True),
    "ui_grey": (26, 4, ("#C9C0B2", "#8D8478"), ("#ADA497", "#968D80"), 12, True),
    "ui_red": (26, 4, ("#F09A78", "#A8432E"), ("#DE6548", "#C24F36"), 12, True),
    "ui_bar": (12, 0, ("#3F2415", "#5B3822"), None, 9),
}


def alone(build, name, shadow, size=1.0):
    """One part as its own image, with room for its shadow."""
    width, height = (side / DETAIL for side in Image.open(PARTS / f"{name}.png").size)
    ax, ay = ANCHORS[name]
    sides = [math.ceil(side * size) + 2 for side in (ax, width - ax, ay, height - ay)]
    if shadow:
        x, y, rx, ry = shadow
        sides = [max(a, math.ceil(b)) for a, b in zip(sides, (rx * 1.2 - x, rx * 1.2 + x, ry * 1.2 - y, ry * 1.2 + y))]
    build(name, single, *sides, name, shadow, size)


def picture(result, scale, name, part, size):
    """A part for menus: no empty space around it, because nine-patches use the very corners."""
    image = Image.open(PARTS / f"{part}.png").convert("RGBA")
    k = size * scale / DETAIL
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
    add("sprout", sprout, 140, 140, 80, 68, outline=.8)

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
    build("trough", single, 36, 38, 28, 26, "trough", None, 1.0)
    for name in ("feed_mill", "bakery", "barn", "market", "coop", "hen_house", "hay", "hay_pile", "tractor", "truck", "crates"):
        alone(build, name, None)
    for name, shadow in (("farmer_man", (4, 0, 20, 7)), ("farmer_woman", (4, 0, 18, 6)), ("rooster", (2, 0, 17, 6)), ("chick", (1, 0, 9, 4))):
        alone(build, name, shadow)

    def grow(name, paint, left, right, top, bottom, seed, *args):
        art = Leaves(scale, left, right, top, bottom, seed)
        paint(art, *args)
        result[name] = (art.finish(), art.anchor)

    for index, (name, args) in enumerate(TREES.items()):
        grow(name, tree, 66, 66, 172, 10, index + 3, *args)
    grow("bush", bush, 44, 44, 46, 10, 5, "oak", None)
    grow("bush_pink", bush, 44, 44, 46, 10, 6, "deep", "#F583B0")
    grow("bush_white", bush, 44, 44, 46, 10, 8, "lime", "#FFFDF2")
    grow("flowers_red", flowers, 28, 28, 30, 8, 1, ["#E8432F", "#F2703A", "#F7A03C"])
    grow("flowers_blue", flowers, 28, 28, 30, 8, 2, ["#8E5BD0", "#B57BE8", "#6F78E0"])
    grow("flowers_white", flowers, 28, 28, 30, 8, 3, ["#FFFFFF", "#FFF3D0", "#FFE56B"])
    grow("tuft", tuft, 18, 18, 20, 4, 4)

    for name, part, size in (("icon_coin", "hud_coin", 1.1), ("icon_gem", "hud_gem", 1), ("icon_poultry_feed", "sack", 1.6), ("ui_shield", "hud_shield", 1),
                             ("ui_wood", "hud_panel", 1), ("ui_button", "hud_button", 1), ("ui_gear", "hud_gear", 1), ("ui_fill", "hud_fill", 1),
                             ("icon_barn", "barn", .24)):
        picture(result, scale, name, part, size)
    for name in ("wheat", "corn", "egg", "bread", "corn_muffin", "plow", "water", "harvest", "drop", "lock", "star"):
        picture(result, scale, f"icon_{name}", f"icon_{name}", .92)
    stone = Image.open(PARTS / "icon_rock.png")
    picture(result, scale, "rock", "icon_rock", .5)
    result["rock"] = (result["rock"][0], (round(stone.width / 8), round(stone.height * .07)))
    result["logo"] = (logo(scale), (380, 105))
    result["smoke"] = (puff(scale, 48, [(-.2, .1, .42, .8), (.25, -.1, .38, .7), (0, -.3, .3, .5)], "#FFFFFF", .72), (24, 24))
    result["cloud_shadow"] = (puff(scale, 96, [(-.35, .05, .4, .8), (.3, .1, .42, .8), (0, -.2, .4, .7), (.05, .3, .3, .5)], "#1B2A3A", .30), (48, 48))
    result["glow"] = (puff(scale, 48, [(0, 0, .5, 1)], "#FFE9A0", .8), (24, 24))
    add("butterfly_a", butterfly, 13, 13, 11, 11, "#FFB52E", "#7A3512", outline=.6, grain=False)
    add("butterfly_b", butterfly, 13, 13, 11, 11, "#7CC8FF", "#24508F", outline=.6, grain=False)
    add("falling_leaf", leaf_fall, 9, 9, 6, 6, outline=.5, grain=False)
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
    return drawn


STANDS_ON_A_POINT = ("tree", "flowers", "sunflowers", "farmer", "tuft")


def cast_shadows(farm, drawn, at, size, k):
    """How dark each spot is because something on the farm blocks the sun."""
    long, near = Image.new("L", size), Image.new("L", size)
    dl, dn = ImageDraw.Draw(long), ImageDraw.Draw(near)
    things = [(q["id"], q["x"], q["y"], q.get("size", 1)) for q in farm["buildings"] + farm["decorations"]]
    for x0, y0, x1, y1 in farm["fences"]:
        things += [("fence_x", x0 + n + .5, y, 1) for n in range(round(x1 - x0)) for y in (y0, y1)]
        things += [("fence_y", x, y0 + n + .5, 1) for n in range(round(y1 - y0)) for x in (x0, x1)]
    for name, gx, gy, grow in things:
        image, (left, bottom) = drawn[name]
        alpha = np.asarray(image.getchannel(3)) > 120
        ox, oy = at(gx, gy)
        point = name.startswith(STANDS_ON_A_POINT)
        for column in range(0, alpha.shape[1]):
            rows = np.flatnonzero(alpha[:, column])
            if not len(rows):
                continue
            x = (column - left) * grow
            low = (rows[-1] - alpha.shape[0] + bottom) * grow
            base = 0 if point else low
            def spot(row):  # a point this high lands further to the right
                high = min(base - (row - alpha.shape[0] + bottom) * grow, 170)
                return ox + (x + high * .52) * k, oy + (base - high * .13) * k
            if point:
                for row in rows[::3]:
                    a, b = spot(row)
                    dl.ellipse([a - 2 * k, b - 1.4 * k, a + 2 * k, b + 1.4 * k], fill=255)
            else:
                dl.line([spot(rows[-1]), spot(rows[0])], fill=255, width=round(2.4 * k))
            if low > -26 * grow or not point:
                dn.ellipse([ox + (x - 5) * k, oy + (low - 3) * k, ox + (x + 7) * k, oy + (low + 5) * k], fill=255)
    long = np.asarray(long.filter(ImageFilter.GaussianBlur(2.2 * k)), np.float32) / 255
    near = np.asarray(near.filter(ImageFilter.GaussianBlur(4 * k)), np.float32) / 255
    return np.maximum(long * .40, near * .46)


def write_ground(drawn):
    """The whole ground as one picture of 2560 x 1280 units, painted at double size."""
    farm = json.loads((ASSETS / "content/map.json").read_text(encoding="utf-8"))
    big, k = (5120, 2560), 2
    center = P(*farm["center"])
    rng = random.Random(11)

    def at(gx, gy):
        x, y = P(gx, gy)
        return ((x - center[0] + 1280) * k, (y - center[1] + 640) * k)

    def cloudy(cell, seed):
        return np.asarray(noise(big, cell, seed, 0, 255), np.float32) / 255

    def flat(color):
        return np.array(rgb(color), np.float32)

    def blend(base, color, mask):
        base += (flat(color) - base) * mask[..., None]

    # Roads bend a little instead of being ruled lines.
    def path(road):
        points = []
        for a, b in zip(road, road[1:]):
            steps = max(2, round(math.dist(a, b) * 8))
            for n in range(steps):
                x, y = lerp(a, b, n / steps)
                if len(road) > 3:
                    if abs(b[0] - a[0]) > abs(b[1] - a[1]):
                        y += .20 * math.sin(x * .9) + .09 * math.sin(x * 2.3)
                    else:
                        x += .20 * math.sin(y * .8 + 1) + .09 * math.sin(y * 2.1)
                points.append((x, y))
        return points + [tuple(road[-1])]

    roads = [path(road) for road in farm["roads"]]
    mask = Image.new("L", big)
    d = ImageDraw.Draw(mask)
    for road, line in zip(farm["roads"], roads):
        r = (64 if len(road) > 3 else 48) * k
        for x, y in line:
            x, y = at(x, y)
            d.ellipse([x - r * 1.2, y - r * .6, x + r * 1.2, y + r * .6], fill=255)
    for gx, gy, r in farm["bare"]:
        x, y = at(gx, gy)
        d.ellipse([x - r * k, y - r * k * .5, x + r * k, y + r * k * .5], fill=255)
    soft = np.asarray(mask.filter(ImageFilter.GaussianBlur(17 * k)), np.float32) / 255
    # The uneven line where grass ends
    level = soft + (cloudy(70 * k, 21) - .5) * .30 + (cloudy(17 * k, 22) - .5) * .16 + (cloudy(5 * k, 23) - .5) * .07
    dirt = np.clip((level - .5) * 26, 0, 1)

    grass = np.empty((big[1], big[0], 3), np.float32)
    grass[:] = flat("#93AE41")
    blend(grass, "#6F9230", np.clip(cloudy(330 * k, 1) * 1.9 - .85, 0, .8))
    blend(grass, "#B4C957", np.clip(cloudy(210 * k, 2) * 2 - 1.1, 0, .75))
    blend(grass, "#5F852B", np.clip(cloudy(60 * k, 3) * 1.8 - 1.1, 0, .32))
    blend(grass, "#A9C24F", np.clip(cloudy(34 * k, 4) * 1.8 - 1.1, 0, .3))
    blend(grass, "#587B28", np.clip((level - .30) * 3.6, 0, .55))  # darker towards the road

    sand = np.empty_like(grass)
    sand[:] = flat("#DDBD85")
    blend(sand, "#EBD2A0", np.clip(cloudy(200 * k, 5) * 2 - .95, 0, .8))
    blend(sand, "#C79F67", np.clip(cloudy(120 * k, 6) * 2 - 1.15, 0, .6))
    blend(sand, "#B98F5B", np.clip(1 - (level - .5) * 4.2, 0, .55))  # trodden rim

    # Wheel tracks: long sweeping strokes, sharp on one side like in the painting
    def tracks(lines, color, strength):
        sharp, fade = Image.new("L", big), Image.new("L", big)
        ds, df = ImageDraw.Draw(sharp), ImageDraw.Draw(fade)
        for line, width in lines:
            ds.line(line, fill=255, width=round(width * k), joint="curve")
            df.line([(x + width * .4 * k, y + width * .35 * k) for x, y in line], fill=255, width=round(width * k), joint="curve")
        a = np.asarray(sharp.filter(ImageFilter.GaussianBlur(.8 * k)), np.float32) / 255
        b = np.asarray(fade.filter(ImageFilter.GaussianBlur(3.4 * k)), np.float32) / 255
        patchy = np.clip(cloudy(60 * k, len(lines)) * 2.2 - .5, .1, 1)
        blend(sand, color, a * (.35 + .65 * b) * patchy * strength)

    dark, light = [], []
    for road, line in zip(farm["roads"], roads):
        if len(road) <= 3:
            continue
        along_x = abs(road[-1][0] - road[0][0]) > abs(road[-1][1] - road[0][1])
        for side in (-.40, -.26, .20, .34, .02):
            wave, phase = rng.uniform(.05, .10), rng.uniform(0, 6)
            pts = []
            for n, (x, y) in enumerate(line):
                shift = side + wave * math.sin(n * .11 + phase)
                pts.append(at(x, y + shift) if along_x else at(x + shift, y))
            (light if side == .02 else dark).append((pts, rng.uniform(4, 8)))
    cx, cy = 7.8, 9.05  # tracks that turn at the crossroads
    for sx, sy in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
        for reach in (2.3, 3.1):
            curve = [(cx + sx * reach * (1 - t) ** 2 + sx * .1, cy + sy * reach * t ** 2 + sy * .1) for t in [n / 24 for n in range(25)]]
            dark.append(([at(*q) for q in curve], rng.uniform(3.5, 6)))
    tracks(dark, "#B68C57", .75)
    tracks(light, "#F3DFB4", .7)

    ground = grass * (1 - dirt[..., None]) + sand * dirt[..., None]
    shade = cast_shadows(farm, drawn, at, big, k)[..., None]
    page = Image.fromarray(np.clip(ground, 0, 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(page)

    def blade(x, y, lean, high, wide, color):
        d.polygon([(x - wide, y), (x + lean * .45 - wide * .4, y - high * .6), (x + lean, y - high), (x + lean * .5 + wide * .7, y - high * .55), (x + wide, y)], fill=color)

    # Pebbles
    for _ in range(900):
        x, y = rng.randrange(20, big[0] - 20), rng.randrange(20, big[1] - 20)
        if level[y, x] < .62:
            continue
        r = rng.uniform(1.2, 3.4) * k
        d.ellipse([x - r, y - r * .55 + k, x + r * 1.3, y + r * .75 + k], fill="#A37C4C")
        d.ellipse([x - r, y - r * .6, x + r, y + r * .6], fill=rng.choice(["#CDB48A", "#BFA57A", "#D9C6A0"]))
        d.ellipse([x - r * .6, y - r * .5, x + r * .1, y], fill="#EADBBB")

    # Overhanging grass where it meets the road
    ys, xs = np.nonzero((dirt[::3, ::3] > .15) & (dirt[::3, ::3] < .85))
    order = np.argsort(ys, kind="stable")
    greens = ["#557A26", "#6F9631", "#88AD3D", "#A3C24C", "#47691F"]
    for n in order:
        if rng.random() > .34:
            continue
        x, y = int(xs[n]) * 3, int(ys[n]) * 3
        high = rng.uniform(4, 9) * k
        d.line([(x - 2 * k, y + 1.6 * k), (x + 3 * k, y + 1.6 * k)], fill="#8F6B3D" if rng.random() < .5 else "#4E6A22", width=k)
        for _ in range(2):
            blade(x + rng.uniform(-3, 3) * k, y + k, rng.uniform(-4, 4) * k, high * rng.uniform(.6, 1.1), 1.1 * k, rng.choice(greens))

    # Tufts in the meadow
    spots = sorted(((rng.randrange(20, big[0] - 20), rng.randrange(30, big[1] - 6)) for _ in range(15000)), key=lambda q: q[1])
    for x, y in spots:
        if level[y, x] > .40:
            continue
        r, g, b = page.getpixel((x, y))
        kind = rng.random()
        if kind < .80:  # short strokes, close to the colour below
            f = rng.choice([.86, .92, 1.08, 1.14])
            color = (min(255, round(r * f)), min(255, round(g * f)), min(255, round(b * f)))
            for lean in (-3, 0, 3):
                blade(x + lean * k, y, (lean + rng.uniform(-1, 1)) * k, rng.uniform(4, 8) * k, .7 * k, color)
        elif kind < .97:
            for lean in (-5, -2.5, 0, 2.5, 5):
                blade(x + lean * .5 * k, y, lean * k, rng.uniform(7, 12) * k, .9 * k, rng.choice(greens))
        else:  # small flowers
            petal = rng.choice(["#FFFFFF", "#FFFFFF", "#FFE45E", "#D9A2F0", "#FFB3C9"])
            for _ in range(rng.randrange(3, 7)):
                fx, fy, size = x + rng.uniform(-13, 13) * k, y + rng.uniform(-6, 6) * k, rng.uniform(1.5, 2.2) * k
                d.line([(fx, fy + 5 * k), (fx, fy)], fill="#4F7324", width=k)
                for a in range(5):
                    px, py = fx + size * math.cos(a * 1.257), fy + size * .75 * math.sin(a * 1.257)
                    d.ellipse([px - size * .7, py - size * .55, px + size * .7, py + size * .55], fill=petal)
                d.ellipse([fx - size * .5, fy - size * .4, fx + size * .5, fy + size * .4], fill="#F2A81D")

    lit = np.asarray(page, np.float32)
    lit = lit * (1 - shade) + lit * np.array([.30, .34, .52], np.float32) * shade
    lit += np.random.default_rng(1).normal(0, 1.6, lit.shape[:2])[..., None]
    page = Image.fromarray(np.clip(lit, 0, 255).astype(np.uint8), "RGB")
    for label, size, quality in (("1x", (2048, 1024), 90), ("1.5x", (4096, 2048), 86)):
        page.resize(size, Image.Resampling.LANCZOS).save(OUT / f"ground_{label}.jpg", quality=quality)
    print("ground: 2048x1024 and 4096x2048")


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
    drawn = {label: write_atlas(label, scale) for label, scale in SCALES.items()}
    write_ground(drawn["1x"])
    write_font("text", 40, 700, 0)
    write_font("title", 36, 800, 3)


if __name__ == "__main__":
    main()
