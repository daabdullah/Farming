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
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

from cut_figures import SHEETS
from interface_art import interface

from generate_placeholder_art import PADDING, SMOOTH

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "android/src/main/assets"
OUT = ASSETS / "farm"
FONT = ROOT / "tools/fonts/BalooDa2.ttf"
PARTS = ROOT / "tools/parts"
SOURCE = ROOT / "tools/source"
FINE = 2  # figure parts turn while the game runs, so they keep twice the detail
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

# Where the legs of an animal are, so that the game can move them
LEGS = json.loads((PARTS / "legs.json").read_text(encoding="utf-8"))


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


def single(c, name, shadow, size):
    if shadow:
        c.shadow(*shadow)  # only for things that move: the rest have theirs in the ground
    c.put(name, 0, 0, size)


def sprouts(c):
    """Rows of small plants, for every crop without its own picture of young plants."""
    for i in range(4):
        for j in range(4):
            x, y = P((i - 1.5) * .46, (j - 1.5) * .46)
            c.put("seedling", x, y + 3, c.rng.choice((.9, 1, 1.1)), flip=c.rng.random() < .5)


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


def texture(name):
    return np.asarray(Image.open(SOURCE / f"{name}.png").convert("RGB"), np.float32)


def sample(tile, u, v):
    """Reads a tile at pixel positions; it repeats in both directions."""
    h, w = tile.shape[:2]
    return tile[np.floor(v).astype(np.int64) % h, np.floor(u).astype(np.int64) % w]


def soil(scale, gain):
    """One field of two by two tiles from the owner's soil picture, laid flat on the ground."""
    fine = scale * 2
    left, top, right, bottom = 132, 72, 132, 68
    ys, xs = np.mgrid[0:round((top + bottom) * fine), 0:round((left + right) * fine)].astype(np.float32) / fine
    x, y = xs - left, ys - top
    gx, gy = x / 128 + y / 64, y / 64 - x / 128
    color = np.clip(sample(texture("soil"), (gy + 1) * 512, (gx + 1) * 512) * np.array(gain, np.float32), 0, 255)
    ragged = np.asarray(noise((xs.shape[1], xs.shape[0]), 5 * fine, 5, 0, 255), np.float32) / 255
    edge = 1 - np.maximum(np.abs(gx), np.abs(gy)) + (ragged - .5) * .09
    alpha = np.clip((edge - .03) * 22, 0, 1)
    color *= (.72 + .28 * np.clip(edge * 7, 0, 1))[..., None]  # a slightly darker rim
    image = Image.fromarray(np.dstack([color * alpha[..., None], alpha * 255]).astype(np.uint8), "RGBA")
    size = (round((left + right) * scale), round((top + bottom) * scale))
    return Image.frombytes("RGBA", size, Image.frombytes("RGBa", image.size, image.tobytes()).resize(size, Image.Resampling.BOX).tobytes()), (left, bottom)


def cutout(result, scale, name, file, size, pivot, folder="figures"):
    """A cut-out picture that turns around its pivot. Pivot and size count in pixels of the sheet."""
    image = Image.open(PARTS / folder / f"{file}.png").convert("RGBA")
    k = size * scale * FINE
    small = image.convert("RGBa").resize((max(1, round(image.width * k)), max(1, round(image.height * k))), Image.Resampling.LANCZOS)
    result[name] = (Image.frombytes("RGBA", small.size, small.tobytes()), (pivot[0] * size * FINE, (image.height - pivot[1]) * size * FINE))


def figures(result, scale):
    specs = json.loads((ASSETS / "content/figures.json").read_text(encoding="utf-8"))
    for figure, spec in specs.items():
        for view, look in spec["views"].items():
            for part, picture in look["parts"].items():
                if "from" in picture:
                    continue  # uses the picture of another view
                x, y = SHEETS[picture["sheet"]][part][:2]
                cutout(result, scale, f"fig_{figure}_{view}_{part}", f"{picture['sheet']}_{part}", spec["scale"] * picture.get("zoom", 1), (picture["pivot"][0] - x, picture["pivot"][1] - y))
        for side, picture in spec.get("grips", {}).items():
            x, y = SHEETS["grip_arms"][picture["sheet"]][:2]
            cutout(result, scale, f"fig_{figure}_grip_{side}", f"grip_arms_{picture['sheet']}", spec["scale"] * picture["zoom"], (picture["pivot"][0] - x, picture["pivot"][1] - y))
    for name, size, pivot in (("basket", .035, (540, 190)), ("watering_can", .037, (592, 200))):
        x, y = SHEETS[name][""][:2]
        cutout(result, scale, f"fig_{name}", name, size, (pivot[0] - x, pivot[1] - y))


def beasts(result, scale):
    """The parts of the animals that can turn, see tools/cut_beasts.py. The game bends them, so the anchor is not used."""
    specs = json.loads((ASSETS / "content/beasts.json").read_text(encoding="utf-8"))
    for beast, spec in specs.items():
        zooms = {"leg_fore": spec["fore"]["zoom"], "leg_hind": spec["hind"]["zoom"]}
        for view, look in spec["views"].items():
            zooms[f"{view}_body"] = 1
            zooms.update({f"{view}_{part}": piece.get("zoom", 1) for part, piece in look.items() if part != "slope"})
        for part in ("body", "tail"):  # one picture for both views
            if (PARTS / "beasts" / f"{beast}_{part}.png").exists():
                zooms[part] = zooms.pop(f"front_{part}")
                zooms.pop(f"back_{part}")
        for part, zoom in zooms.items():
            cutout(result, scale, f"beast_{beast}_{part}", f"{beast}_{part}", spec["scale"] * zoom, (0, 0), "beasts")


def stand_ins():
    """The pictures that are still missing, and what is shown instead."""
    return json.loads((ASSETS / "content/stand_ins.json").read_text(encoding="utf-8"))


def portrait(scale, figure):
    """A standing bird put together from its parts, for the menus."""
    spec = json.loads((ASSETS / "content/figures.json").read_text(encoding="utf-8"))[figure]
    look, k = spec["views"]["front"], 2.0
    size, ground = 1100, (550, 960)
    page = Image.new("RGBA", (size, size))
    body = look["parts"]["body"]
    legs = {"thigh": "body", "shin": "thigh", "foot": "shin"}
    places = {}

    def place(part):
        """Where the pivot of a part is, in sheet pixels of the body's size, from the pivot of the body."""
        if part == "body":
            return 0.0, 0.0
        kind, _, side = part.partition("_")
        if kind in ("shin", "foot"):
            above = look["parts"][f"{legs[kind]}_{side}"]
            x, y = place(f"{legs[kind]}_{side}")
            return x + above["end"][0] - above["pivot"][0], y + above["end"][1] - above["pivot"][1]
        joint = look["joints"][{"head": "neck", "wing": "wing", "thigh": f"hip_{side}"}[kind]]
        return joint[0] - body["pivot"][0], joint[1] - body["pivot"][1]

    for part in look["order"]:
        places[part] = place(part)
    foot = look["parts"]["foot_rear"]
    floor = places["foot_rear"][1] + foot["sole"] - foot["pivot"][1]
    for part in look["order"]:
        picture = look["parts"][part]
        view, name = picture.get("from", f"front/{part}").split("/")
        source = spec["views"][view]["parts"][name]
        x0, y0 = SHEETS[source["sheet"]][name][:2]
        zoom = picture.get("zoom", 1)
        image = Image.open(PARTS / "figures" / f"{source['sheet']}_{name}.png").convert("RGBA")
        image = image.resize((round(image.width * zoom), round(image.height * zoom)), Image.Resampling.LANCZOS)
        layer = Image.new("RGBA", page.size)
        x, y = places[part]
        layer.paste(image, (round(ground[0] + x - (picture["pivot"][0] - x0) * zoom), round(ground[1] + y - floor - (picture["pivot"][1] - y0) * zoom)))
        page = Image.alpha_composite(page, layer)
    x0, y0, x1, y1 = page.getbbox()
    k = spec["scale"] * scale * k
    small = page.crop((x0, y0, x1, y1)).convert("RGBa").resize((round((x1 - x0) * k), round((y1 - y0) * k)), Image.Resampling.LANCZOS)
    return Image.frombytes("RGBA", small.size, small.tobytes()), ((ground[0] - x0) * k / scale, (y1 - ground[1]) * k / scale)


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


NEW_CROPS = ("radish", "alfalfa", "carrot", "lettuce", "strawberry", "pea", "oats", "turnip", "tomato", "onion")


def images(scale):
    result = {}

    def add(name, paint, left, right, top, bottom, *args, **finish):
        art = Art(scale, left, right, top, bottom)
        paint(art, *args)
        result[name] = (art.finish(**finish), art.anchor)

    add("soil_wild", soil_wild, 132, 132, 72, 68, outline=0)
    result["soil_plowed"] = soil(scale, (2.05, 1.95, 1.8))
    result["soil_wet"] = soil(scale, (1.3, 1.2, 1.15))
    figures(result, scale)
    beasts(result, scale)
    result["shadow"] = (puff(scale, 32, [(0, 0, .5, 1)], "#1C2A10", .85), (16, 16))
    def build(name, paint, left, right, top, bottom, *args, fine=1):
        # Drawn larger first when parts have to move by less than a pixel.
        art = Collage(scale * fine, left, right, top, bottom)
        paint(art, *args)
        image = art.finish()
        if fine > 1:
            size = (round((left + right) * scale), round((top + bottom) * scale))
            image = Image.frombytes("RGBA", size, Image.frombytes("RGBa", image.size, image.tobytes()).resize(size, Image.Resampling.BOX).tobytes())
        # Empty borders only waste space on the page.
        x0, y0, x1, y1 = image.getchannel(3).getbbox()
        left, bottom = art.anchor
        result[name] = (image.crop((x0, y0, x1, y1)), (round(left - x0 / scale, 2), round(bottom - (image.height - y1) / scale, 2)))

    for name in ("feed_mill", "bakery", "barn", "market", "coop", "hen_house", "trough", "hay_pile", "tractor", "truck",
                 "tree", "tree_b", "tree_c", "bush", "bush_pink", "bush_white", "sunflowers", "fence_x", "fence_y",
                 "cow_shed", "sheep_shed", "breeding_barn", "goat_house", "stable", "rabbit_hutch", *LEGS,
                 "order_board", "mailbox", "banyan_tree", "weeds", "boulder",
                 "wheat_young", "wheat_mid", "wheat_ripe", "corn_young", "corn_mid", "corn_ripe"):
        alone(build, name, None)
    # New pictures of animals and homes are used as soon as they are in tools/parts.
    for name in stand_ins():
        if not name.startswith("icon_") and (PARTS / f"{name}.png").exists():
            alone(build, name, None)
    for breed in ("leghorn", "rhode_island_red"):
        result[f"chicken_{breed}"] = portrait(scale, breed)
    for crop in NEW_CROPS:
        alone(build, f"{crop}_mid", None)
        alone(build, f"{crop}_ripe", None)
    build("crop_young", sprouts, 132, 132, 90, 68)
    def grow(name, paint, left, right, top, bottom, seed, *args):
        art = Leaves(scale, left, right, top, bottom, seed)
        paint(art, *args)
        result[name] = (art.finish(), art.anchor)

    grow("flowers_red", flowers, 28, 28, 30, 8, 1, ["#E8432F", "#F2703A", "#F7A03C"])
    grow("flowers_blue", flowers, 28, 28, 30, 8, 2, ["#8E5BD0", "#B57BE8", "#6F78E0"])
    grow("flowers_white", flowers, 28, 28, 30, 8, 3, ["#FFFFFF", "#FFF3D0", "#FFE56B"])
    grow("tuft", tuft, 18, 18, 20, 4, 4)

    for name in ("wheat", "corn", "egg", "poultry_feed", "bread", "corn_muffin", "coin", "gem", "plow", "water", "harvest", "lock", "storage", "drop",
                 "plank", "nail", "brick", "hammer", "trophy", "letter", "truck_order", "lantern", "milk", "goat_milk", "wool", "horsehair", "angora_wool", "livestock_feed", "herd_feed", "rabbit_feed", *NEW_CROPS,
                 *(name[5:] for name in stand_ins() if name.startswith("icon_") and (PARTS / f"{name}.png").exists())):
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
    result.update(interface(scale))
    white = Image.new("RGBA", (8, 8), "white")
    result["white"] = (white, (0, 0))
    return result


def pack(images, width, height):
    """Puts each image, tallest first, at the lowest free spot. Returns None if they do not fit."""
    places, skyline = {}, [(PADDING, PADDING, width - PADDING)]  # x, y and width of each free stretch
    for name, image in sorted(images.items(), key=lambda item: (-item[1].height, item[0])):
        w, h = image.width + PADDING, image.height + PADDING
        best = None
        for i, (x, _, _) in enumerate(skyline):
            if x + w > width:
                break
            y = max(sy for sx, sy, sw in skyline[i:] if sx < x + w)
            if y + h <= height and (best is None or (y, x) < best):
                best = (y, x)
        if best is None:
            return None
        y, x = best
        places[name] = (x, y)
        rest = []
        for sx, sy, sw in skyline:
            if sx < x:
                rest.append((sx, sy, min(sw, x - sx)))
            if sx + sw > x + w:
                start = max(sx, x + w)
                rest.append((start, sy, sx + sw - start))
        skyline = sorted(rest + [(x, y + h, w)])
    return places


# Pictures for menus and signs have their own page, and so do the crops, so all pages stay small.
MENU = ("ui_", "icon_", "logo", "sparkle", "confetti", "bubble", "glow", "white")
MENU_SIZES = [(1024, 512), (1024, 1024), (2048, 1024)]


def write_atlas(label, scale):
    drawn = images(scale)
    menu = {name for name in drawn if name.startswith(MENU)}
    crops = {name for name in drawn if name.endswith(("_young", "_mid", "_ripe"))}
    lines = []
    for file, names, sizes in ((f"farm_{label}.png", drawn.keys() - menu - crops, PAGE_SIZES), (f"crops_{label}.png", crops, PAGE_SIZES),
                               (f"menu_{label}.png", menu, MENU_SIZES)):
        for width, height in sizes:
            places = pack({name: drawn[name][0] for name in names}, width, height)
            if places:
                break
        else:
            raise SystemExit(f"The images of {file} do not fit on one page")
        page = Image.new("RGBA", (width, height))
        lines += [file, f"size:{width},{height}", "format:RGBA8888", "filter:MipMapLinearNearest,Linear", "repeat:none", "pma:true"]
        for name in sorted(places):
            image, anchor = drawn[name]
            x, y = places[name]
            page.paste(image, (x, y))
            if name == "white":  # stay away from the soft edge
                lines += [name, f"bounds:{x + 2},{y + 2},4,4", "anchor:0,0"]
            else:
                lines += [name, f"bounds:{x},{y},{image.width},{image.height}", f"anchor:{round(anchor[0] * 100)},{round(anchor[1] * 100)}"]  # hundredths: libGDX only reads whole numbers
            if name in LEGS:  # thousandths of the width, then of the height
                lines.append("legs:" + ",".join(str(round(place * 1000)) for place in [*LEGS[name]["legs"], LEGS[name]["hip"]]))
        lines.append("")
        page.save(OUT / file, optimize=True)
        print(f"{file}: {width}x{height}, {len(places)} images")
    (OUT / f"farm_{label}.atlas").write_text("\n".join(lines), encoding="utf-8", newline="\n")
    return drawn


STANDS_ON_A_POINT = ("tree", "banyan", "sunflowers", "tuft", "flowers", "bush")


def contact_shadows(farm, drawn, at, size, k):
    """Soft shade where things touch the ground. The sun is at the top left."""
    layer = Image.new("L", size)
    d = ImageDraw.Draw(layer)
    borrowed = stand_ins()
    things = []
    for q in farm["buildings"] + farm["decorations"]:
        name, grow = q["id"], q.get("size", 1)
        if name not in drawn:
            name, grow = borrowed[name]["picture"], grow * borrowed[name]["size"]
        things.append((name, q["x"], q["y"], grow))
    for x0, y0, x1, y1 in farm["fences"]:
        things += [("fence_x", x0 + n + .5, y, 1) for n in range(round(x1 - x0)) for y in (y0, y1)]
        things += [("fence_y", x, y0 + n + .5, 1) for n in range(round(y1 - y0)) for x in (x0, x1)]
    for name, gx, gy, grow in things:
        image, (left, bottom) = drawn[name]
        ox, oy = at(gx, gy)
        if name.startswith(STANDS_ON_A_POINT):
            r = image.width * grow * (.30 if name.startswith(("tree", "banyan")) else .42)
            d.ellipse([ox + (-r * .8) * k, oy - r * .36 * k, ox + r * 1.25 * k, oy + r * .52 * k], fill=170)
            continue
        alpha = np.asarray(image.getchannel(3)) > 120
        for column in range(0, alpha.shape[1], 2):
            rows = np.flatnonzero(alpha[:, column])
            if len(rows):
                x, low = (column - left) * grow, (rows[-1] - alpha.shape[0] + bottom) * grow
                r = 4 if name.startswith("fence") else 11
                d.ellipse([ox + (x - r) * k, oy + (low - r * .7) * k, ox + (x + r * 1.7) * k, oy + (low + r * .7) * k], fill=190)
    return np.asarray(layer.filter(ImageFilter.GaussianBlur(5 * k)), np.float32) / 255 * .62


def write_ground(drawn):
    """The whole ground, put together from the owner's grass and path and cut into tiles of 1280 x 640 units."""
    farm = json.loads((ASSETS / "content/map.json").read_text(encoding="utf-8"))
    wide, high = farm["size"]
    k = 1.6
    big = (round(wide * k), round(high * k))
    center = P(*farm["center"])

    def at(gx, gy):
        x, y = P(gx, gy)
        return ((x - center[0] + wide / 2) * k, (y - center[1] + high / 2) * k)

    def cloudy(cell, seed):
        return np.asarray(noise(big, cell * k, seed, 0, 255), np.float32) / 255

    ys, xs = np.mgrid[0:big[1], 0:big[0]].astype(np.float32) / k
    wx, wy = xs - wide / 2 + center[0], ys - high / 2 + center[1]
    gx, gy = wx / 128 + wy / 64, wy / 64 - wx / 128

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

    mask = Image.new("L", big)
    d = ImageDraw.Draw(mask)
    mains = []
    for road in farm["roads"]:
        line = path(road)
        if len(road) > 3:
            mains.append(line)
        r = (64 if len(road) > 3 else 48) * k
        for x, y in line:
            x, y = at(x, y)
            d.ellipse([x - r * 1.2, y - r * .6, x + r * 1.2, y + r * .6], fill=255)
    for x, y, r in farm["bare"]:
        x, y = at(x, y)
        d.ellipse([x - r * k, y - r * k * .5, x + r * k, y + r * k * .5], fill=255)
    soft = np.asarray(mask.filter(ImageFilter.GaussianBlur(15 * k)), np.float32) / 255
    # The uneven line where grass ends
    level = soft + (cloudy(70, 21) - .5) * .26 + (cloudy(17, 22) - .5) * .20 + (cloudy(6, 23) - .5) * .12
    dirt = np.clip((level - .5) * 14, 0, 1)[..., None]

    # Two shifted layers of grass, mixed in patches, hide that the picture repeats.
    tile = texture("grass")
    zoom = 1024 / 400
    patches = np.clip((cloudy(120, 1) - .5) * 5 + .5, 0, 1)[..., None]
    grass = sample(tile, wx * zoom, wy * zoom) * (1 - patches) + sample(tile, wx * zoom + 211, wy * zoom + 307)[..., :] * patches
    light = 1 + (cloudy(330, 2) - .5) * .34 + (cloudy(110, 3) - .5) * .16
    grass *= (light * np.clip(1.12 - (level - .1) * .5, .82, 1.06))[..., None]
    grey = grass.mean(2, keepdims=True)
    grass = np.clip(grey + (grass - grey) * 1.03, 0, 255) * np.array([1.0, .97, 1.0], np.float32)

    # Wheel tracks follow the two long roads. Yards and the crossing use the part of the picture without tracks.
    earth = texture("path")
    plain = earth[:, 385:660].copy()
    fade = np.linspace(0, 1, 60, dtype=np.float32)[None, :, None]  # the right edge runs into the left one
    plain[:, :60] = plain[:, :60] * fade + plain[:, -60:] * (1 - fade)
    plain = plain[:, :-60]
    sand = sample(plain, wx * 2.6, wy * 4.2)
    for line in mains:
        points = np.array(line, np.float32)
        along_x = abs(points[-1, 0] - points[0, 0]) > abs(points[-1, 1] - points[0, 1])
        main, side = (gx, gy) if along_x else (gy, gx)
        order = np.argsort(points[:, 0 if along_x else 1])
        middle = np.interp(main, points[order, 0 if along_x else 1], points[order, 1 if along_x else 0])
        away = side - middle
        crossing = np.hypot(gx - 7.8, gy - 9.05)
        near = np.clip((.82 - np.abs(away)) * 6, 0, 1) * np.clip((crossing - 1.0) * 1.6, 0, 1)
        sand += (sample(earth, 505 + away * 500, main * 500) - sand) * near[..., None]
    sand *= (1.10 + (cloudy(200, 5) - .5) * .16 - .30 * np.clip(1 - (level - .5) * 4.5, 0, 1))[..., None]

    ground = grass * (1 - dirt) + sand * dirt
    shade = contact_shadows(farm, drawn, at, big, k)[..., None]
    ground = ground * (1 - shade) + ground * np.array([.32, .36, .46], np.float32) * shade
    page = Image.fromarray(np.clip(ground, 0, 255).astype(np.uint8), "RGB")
    for label, tile, quality in (("1x", (1024, 512), 90), ("1.5x", (2048, 1024), 86)):
        columns, rows = wide // 1280, high // 640
        whole = page.resize((tile[0] * columns, tile[1] * rows), Image.Resampling.LANCZOS)
        for row in range(rows):
            for column in range(columns):
                x, y = column * tile[0], row * tile[1]
                whole.crop((x, y, x + tile[0], y + tile[1])).save(OUT / f"ground_{label}_{column}_{row}.jpg", quality=quality)
    print(f"ground: {columns} x {rows} tiles")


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
    with ProcessPoolExecutor() as workers:
        jobs = [workers.submit(write_atlas, label, scale) for label, scale in SCALES.items()]
        write_ground(jobs[0].result())
        jobs[1].result()
    write_font("text", 40, 700, 0)
    write_font("title", 36, 800, 3)


if __name__ == "__main__":
    main()
