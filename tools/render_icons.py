"""Renders the item and tool icons as small 3D models.

Needs Python 3, Pillow and NumPy. Run from anywhere:
    python tools/render_icons.py            all icons
    python tools/render_icons.py wheat egg  only these

Each icon is a list of solid shapes. A ray is followed from every pixel until
it meets a shape, then lit from the upper left like the rest of the farm.
Results go to tools/parts. x goes right, y up and z towards the viewer, and
the visible area reaches from -1 to 1.
"""
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

PARTS = Path(__file__).resolve().parent / "parts"
SIZE, OUT = 288, 144
LIGHT = np.array([-.52, .68, .62]) / np.linalg.norm([-.52, .68, .62])


def v(*a):
    return np.array(a, np.float32)


def color(text):
    return (np.array([int(text[i:i + 2], 16) for i in (1, 3, 5)], np.float32) / 255) ** 2.2


def length(p):
    return np.sqrt((p * p).sum(-1))


def turn(p, axis, degrees):
    c, s = np.cos(np.radians(degrees)), np.sin(np.radians(degrees))
    a, b = [(1, 2), (2, 0), (0, 1)]["xyz".index(axis)]
    q = p.copy()
    q[..., a], q[..., b] = c * p[..., a] + s * p[..., b], -s * p[..., a] + c * p[..., b]
    return q


def ellipsoid(p, center, radii):
    q, r = p - v(*center), v(*radii)
    k0, k1 = length(q / r), length(q / (r * r))
    return k0 * (k0 - 1) / np.maximum(k1, 1e-6)


def capsule(p, a, b, ra, rb=None):
    a, b, rb = v(*a), v(*b), ra if rb is None else rb
    t = np.clip(((p - a) @ (b - a)) / ((b - a) @ (b - a)), 0, 1)
    return length(p - a - t[..., None] * (b - a)) - (ra + (rb - ra) * t)


def box(p, center, half, r):
    q = np.abs(p - v(*center)) - v(*half) + r
    return length(np.maximum(q, 0)) + np.minimum(q.max(-1), 0) - r


def can(p, center, height, bottom, top, r=.03):
    """An upright round body whose radius changes from bottom to top."""
    q = p - v(*center)
    radius = bottom + (top - bottom) * np.clip(q[..., 1] / (2 * height) + .5, 0, 1)
    d = np.stack([np.hypot(q[..., 0], q[..., 2]) - radius, np.abs(q[..., 1]) - height], -1) + r
    return (np.minimum(d.max(-1), 0) + length(np.maximum(d, 0)) - r) * .9


def ring(p, center, radius, thick):
    q = p - v(*center)
    return np.hypot(np.hypot(q[..., 0], q[..., 1]) - radius, q[..., 2]) - thick


def smooth(a, b, k):
    h = np.clip(.5 + .5 * (b - a) / k, 0, 1)
    return b + (a - b) * h - k * h * (1 - h)


def grain(p, scale, seed=0):
    """Cheap smooth noise between -1 and 1."""
    rng, total = np.random.default_rng(seed), 0
    for _ in range(5):
        total = total + np.sin(p @ (rng.normal(size=3).astype(np.float32) * scale) + rng.uniform(0, 6.28))
    return total / 5


def wood(p, axis=1):
    q = p * np.array([1 if i != axis else .12 for i in range(3)], np.float32)
    t = (.5 + .5 * grain(q, 42, 3))[..., None]
    return color("#8A4B22") * (1 - t) + color("#C98445") * t


# Each model returns a list of (distance, colour or colours, shine).

def wheat(p):
    parts, gold = [], color("#E8A62A")
    stalks, ears = [], [[], []]
    for lean, z, up in ((-27, -.12, 0), (27, -.12, 0), (0, .12, .06)):
        q = turn(p - v(0, -.42, z), "z", lean)
        stalks.append(capsule(q, (0, -.5, 0), (0, .62 + up, 0), .026))
        for i in range(6):
            y = .46 + up + i * .125
            for side in (-1, 1):
                g = turn(q - v(side * .085, y, 0), "z", side * 30)
                ears[i % 2].append(ellipsoid(g, (0, 0, 0), (.08, .135, .085)))
            ears[i % 2].append(ellipsoid(q, (0, y + .05, .075), (.065, .12, .06)))
        ears[0].append(ellipsoid(q, (0, 1.24 + up, 0), (.06, .13, .06)))
    parts.append((np.minimum.reduce(stalks), color("#C99A35"), .1))
    parts.append((np.minimum.reduce(ears[0]), gold, .35))
    parts.append((np.minimum.reduce(ears[1]), color("#F5BC40"), .35))
    band = turn(p, "x", 90)
    parts.append((ring(band, (0, .02, .44), .115, .05), color("#D5342B"), .3))
    return parts


def corn(p):
    q = turn(p - v(.02, .02, 0), "z", -16)
    y = q[..., 1]
    body = ellipsoid(q, (0, .14, 0), (.33, .80, .33))
    angle = np.arctan2(q[..., 0], q[..., 2])
    rows = np.abs(np.cos(angle * 6.5)) ** .6 * np.abs(np.cos(y * 21)) ** .6
    kernels = body - .035 * rows * np.clip((.95 - y) * 3, 0, 1)
    tint = (.5 + .5 * np.sin(np.round(angle * 13 / 6.28) * 7 + np.round(y * 6.7) * 5))[..., None]
    parts = [(kernels * .75, color("#F7B416") * (1 - tint) + color("#FFD23E") * tint, .55)]
    for side, spin, size in ((-1, 0, 1), (1, 0, 1), (.15, 1, .8)):
        g = turn(turn(q - v(side * .2, -.42, .12 + spin * .16), "z", side * 19), "y", side * 38)
        curl = g.copy()
        curl[..., 2] += .5 * (g[..., 0] ** 2) * 2 - .10 * g[..., 1]
        leaf = np.maximum(ellipsoid(curl, (0, .05, 0), (.25 * size, .62 * size, .05)), -1e3)
        vein = (.5 + .5 * np.cos(g[..., 0] * 60))[..., None]
        parts.append((leaf * .6, color("#3E8E22") * (1 - vein) + color("#7CC63A") * vein, .3))
    parts.append((capsule(q, (0, -.66, 0), (0, -.9, 0), .085, .075), color("#8DBB4A"), .1))
    return parts


def egg(p):
    def one(center, lean, size):
        q = turn(p - v(*center), "z", lean) / size
        q = q * np.stack([1 + .20 * q[..., 1], np.ones_like(q[..., 1]), 1 + .20 * q[..., 1]], -1)
        return ellipsoid(q, (0, 0, 0), (.45, .60, .45)) * size * .85
    speck = np.clip(grain(p, 34, 5) * 5 - 2.6, 0, 1)[..., None] * .35
    return [(one((-.30, .12, -.2), 14, 1.0), color("#FFF3E2"), .5),
            (one((.30, -.12, .25), -12, 1.0), color("#E9A56C") * (1 - speck) + color("#A8602F") * speck, .5)]


def bread(p):
    q = turn(turn(p, "z", 24), "x", -18)
    body = ellipsoid(q, (0, 0, 0), (.92, .43, .48)) + .012 * grain(q, 9, 2)
    slash, cream = np.zeros_like(body), color("#F6CF8C")
    for x in (-.48, -.16, .16, .48):
        g = turn(q - v(x, .05, .4), "z", -28)
        slash = np.maximum(slash, np.exp(-(g[..., 0] / .062) ** 2) * (np.abs(g[..., 1]) < .30) * (q[..., 2] > 0))
    toast = np.clip(.5 + .5 * grain(q, 5, 8) + q[..., 1] * .5, 0, 1)[..., None]
    crust = color("#C9711F") * toast + color("#E79A3C") * (1 - toast)
    s = slash[..., None]
    return [((body + .045 * slash) * .8, crust * (1 - s) + cream * s, .32)]


def corn_muffin(p):
    q = turn(p, "x", 14)
    angle = np.arctan2(q[..., 0], q[..., 2])
    ridge = np.cos(angle * 18)
    cup = can(q, (0, -.42, 0), .36, .40, .60) - .022 * ridge
    stripe = (.5 + .5 * ridge)[..., None]
    top = smooth(ellipsoid(q, (0, .10, 0), (.76, .30, .76)), ellipsoid(q, (0, .30, 0), (.56, .42, .56)), .16) + .03 * grain(q, 9, 4)
    bake = np.clip(.45 + .4 * grain(q, 7, 6), 0, 1)[..., None]
    parts = [(cup * .7, color("#B3231F") * (1 - stripe) + color("#EE4A3A") * stripe, .25),
             (top * .75, color("#D98A22") * bake + color("#F7C24C") * (1 - bake), .28)]
    rng, bits = np.random.default_rng(2), []
    for x, y in ((-.36, .34), (-.08, .58), (.28, .46), (.02, .26), (-.5, .12), (.46, .16), (.22, .12), (-.22, .14)):
        z = .74 * np.sqrt(max(.05, 1 - (x / .76) ** 2 - ((y - .1) / .66) ** 2))
        bits.append(ellipsoid(turn(q - v(x, y, z), "z", rng.uniform(-60, 60)), (0, 0, 0), (.085, .065, .06)))
    parts.append((np.minimum.reduce(bits), color("#FFDF3A"), .6))
    return parts


def plow(p):
    q = turn(turn(p, "z", -42), "y", 18)
    curve = q.copy()
    curve[..., 2] += 1.1 * q[..., 0] ** 2 - .12
    y = q[..., 1]
    width = .36 * np.clip((y + 1.12) * 1.9, .02, 1) ** .55
    blade = np.maximum(np.maximum(np.abs(curve[..., 0]) - width, np.abs(y + .66) - .36), np.abs(curve[..., 2]) - .035) * .6 - .015
    edge = np.clip((-.78 - y) * 9, 0, 1)[..., None]
    return [(blade, color("#8FA3B0") * (1 - edge) + color("#DCE7EE") * edge, 1.1),
            (capsule(q, (0, -.42, .06), (0, -.12, .04), .10, .085), color("#5F717D"), .9),
            (capsule(q, (0, -.15, .04), (0, .78, 0), .066), wood(q), .3),
            (capsule(q, (-.22, .98, 0), (.22, .98, 0), .07), color("#D23B2B"), .5),
            (np.minimum(capsule(q, (0, .74, 0), (-.21, .97, 0), .045), capsule(q, (0, .74, 0), (.21, .97, 0), .045)), color("#5F717D"), .8)]


def water(p):
    q = turn(turn(p - v(-.14, -.12, 0), "y", -14), "x", 16)
    metal, dark = color("#2F9BD6"), color("#1B6FA8")
    body = can(q, (0, -.18, 0), .42, .50, .44, .05)
    rims = np.minimum(ring(turn(q, "x", 90), (0, 0, -.22), .445, .035), ring(turn(q, "x", 90), (0, 0, .15), .475, .02))
    rims = np.minimum(rims, ring(turn(q, "x", 90), (0, 0, .60), .50, .035))
    top = ellipsoid(q, (0, .24, 0), (.43, .13, .43))
    spout = capsule(q, (.40, -.36, 0), (.92, .40, 0), .10, .055)
    rose = capsule(q, (.90, .38, 0), (1.0, .52, 0), .06, .15)
    handle = np.maximum(ring(q, (0, .28, 0), .42, .05), -(q[..., 1] - .28))
    grip = np.maximum(ring(q, (-.46, -.12, 0), .30, .05), q[..., 0] + .40)
    parts = [(np.minimum(body, top), metal, .9), (rims, dark, .9), (smooth(spout, rose, .04), metal, .9),
             (np.minimum(handle, grip), color("#F2B632"), .8)]
    drops = [ellipsoid(p, c, (.05, .085, .05)) for c in ((.93, .12, .1), (.80, -.10, .15), (.97, -.28, .1))]
    parts.append((np.minimum.reduce(drops), color("#6FD2FF"), 1.2))
    return parts


def harvest(p):
    q = turn(p - v(.06, .18, 0), "y", 14)
    outer = np.hypot(q[..., 0], q[..., 1]) - .74
    inner = .60 - np.hypot(q[..., 0] - .13, q[..., 1] + .05)
    flat = np.maximum(outer, inner)
    cutoff = -(q[..., 1] + .34) - .02
    sharp = np.clip((-inner) * 9, 0, 1)
    blade = np.maximum(np.maximum(flat, cutoff), np.abs(q[..., 2]) - (.012 + .05 * sharp)) * .7 - .008
    edge = (1 - sharp)[..., None]
    a, b = (-.60, -.38, 0), (-.74, -1.06, .05)
    h = turn(q, "z", -12)
    return [(blade, color("#8799A6") * (1 - edge) + color("#EFF6FA") * edge, 1.2),
            (capsule(q, a, b, .105, .125), wood(h), .35),
            (capsule(q, (-.58, -.28, 0), (-.61, -.43, 0), .125), color("#E0A62C"), .9)]


def drop(p):
    y = np.clip((p[..., 1] + .9) / 1.7, 0, 1)[..., None]
    around, up = np.hypot(p[..., 0], p[..., 2]), p[..., 1] + .30
    lean = np.sqrt(.75)  # the cone touches the ball without a step
    shape = np.where(up * lean > around * .5, around * lean + (up - 1.16) * .5, np.hypot(around, up) - .58) - .02
    return [(shape, color("#1D8FE8") * (1 - y) + color("#6FD0FF") * y, .69)]


def rock(p):
    lump = smooth(ellipsoid(p, (-.18, -.1, 0), (.62, .5, .5)), ellipsoid(p, (.42, -.28, .1), (.44, .32, .4)), .08)
    facets = np.abs(((p @ v(2.1, 1.3, .7)) % 1) - .5) + np.abs(((p @ v(-1.2, 1.9, 1.1)) % 1) - .5)
    moss = np.clip((p[..., 1] - .12) * 5 + grain(p, 9, 3) * 1.6, 0, 1)[..., None] * .8
    stone = color("#8F8A80") * (.85 + .25 * grain(p, 12, 1))[..., None]
    return [((lump + .10 * facets) * .6, stone * (1 - moss) + color("#7F9A3A") * moss, .12)]


def lock(p):
    q = turn(turn(p, "y", -20), "x", 10)
    body = box(q, (0, -.32, 0), (.60, .48, .26), .15)
    shackle = np.minimum(np.maximum(ring(q, (0, .32, 0), .36, .095), -(q[..., 1] - .32)),
                         np.minimum(capsule(q, (-.36, .32, 0), (-.36, 0, 0), .095), capsule(q, (.36, .32, 0), (.36, 0, 0), .095)))
    hole = np.minimum(ellipsoid(q, (0, -.24, .27), (.115, .115, .035)), box(q, (0, -.42, .265), (.05, .15, .03), .02))
    return [(body, color("#F5AE1F"), .9), (box(q, (0, -.32, 0), (.625, .30, .235), .09), color("#FFCB45"), .8),
            (shackle, color("#AEBCC8"), 1.2), (hole, color("#4A2A12"), .1)]


def star(p):
    q = turn(turn(p, "y", -16), "x", 8)
    angle = np.arctan2(q[..., 0], q[..., 1])
    r = np.hypot(q[..., 0], q[..., 1])
    a = np.abs((angle + np.pi / 5) % (2 * np.pi / 5) - np.pi / 5)
    x, y = r * np.sin(a), r * np.cos(a)
    tip, notch = np.array([0, .98]), np.array([.46 * np.sin(np.pi / 5), .46 * np.cos(np.pi / 5)])
    n = np.array([tip[1] - notch[1], notch[0] - tip[0]]); n = n / np.linalg.norm(n)
    side = (x - tip[0]) * n[0] + (y - tip[1]) * n[1]
    puff = .05 + .30 * np.clip(-side / .38, 0, 1) ** .7
    return [((np.maximum(side + .06, np.abs(q[..., 2]) - puff) - .06) * .55, color("#FFC21C"), 1.0)]


MODELS = {"wheat": wheat, "corn": corn, "egg": egg, "bread": bread, "corn_muffin": corn_muffin, "plow": plow,
          "water": water, "harvest": harvest, "drop": drop, "lock": lock, "star": star, "rock": rock}


def render(name):
    model = MODELS[name]
    distance = lambda p: np.minimum.reduce([part[0] for part in model(p)])
    zoom = 1.12 if name not in ("wheat", "water") else 1.22
    axis = (np.arange(SIZE, dtype=np.float32) + .5) / SIZE * 2 - 1
    x, y = np.meshgrid(axis * zoom, -axis * zoom)
    p = np.stack([x, y, np.full_like(x, 1.6)], -1).reshape(-1, 3)
    near = np.full(len(p), 9, np.float32)
    active = np.arange(len(p))
    for _ in range(90):
        d = distance(p[active])
        near[active] = np.minimum(near[active], d)
        p[active, 2] -= d * .9
        active = active[(d > .0015) & (p[active, 2] > -1.6)]
        if not len(active):
            break
    hit = near < .006
    q = p[hit]
    e = .004
    normal = np.stack([distance(q + v(*(e * (i == j) for j in range(3)))) - distance(q - v(*(e * (i == j) for j in range(3)))) for i in range(3)], -1)
    normal /= np.maximum(length(normal), 1e-6)[:, None]
    parts = model(q)
    index = np.argmin([part[0] for part in parts], 0)
    base = np.stack([np.broadcast_to(part[1], q.shape) for part in parts])[index, np.arange(len(q))]
    shine = np.array([part[2] for part in parts], np.float32)[index]
    lit = np.ones(len(q), np.float32)  # soft shadow
    t = np.full(len(q), .05, np.float32)
    for _ in range(18):
        d = distance(q + normal * .02 + LIGHT.astype(np.float32) * t[:, None])
        lit = np.minimum(lit, np.clip(.5 + 5 * d / t, 0, 1))
        t += np.clip(d, .03, .15)
    open_sky = np.ones(len(q), np.float32)
    for h in (.05, .12, .24):
        open_sky -= np.clip(h - distance(q + normal * h), 0, 1) * .9
    open_sky = np.clip(open_sky, .25, 1)
    key = np.clip(normal @ LIGHT, 0, 1) * lit
    half = LIGHT + np.array([0, 0, 1]); half = half / np.linalg.norm(half)
    gloss = np.clip(normal @ half, 0, 1)
    rim = (1 - np.clip(normal[:, 2], 0, 1)) ** 3
    sky = .5 + .5 * normal[:, 1]
    out = base * (key[:, None] * v(2.05, 1.92, 1.66) + (open_sky * (.30 + .42 * sky))[:, None] * v(.92, 1.0, 1.12) + (open_sky * .16)[:, None])
    # Metal mirrors a bright sky above a dark horizon.
    mirror = np.clip((shine - .7) * 1.6, 0, .75)[:, None]
    band = np.clip(np.sin((normal[:, 1] * .9 + normal[:, 0] * .35) * 4.2 + .6) * .5 + .5, 0, 1)[:, None]
    out = out * (1 - mirror * .5) + mirror * base * band * 1.5
    out += (shine * (gloss ** 48) * 1.15 + shine * .22 * gloss ** 9)[:, None] * lit[:, None] * v(1, .97, .9)
    out += (rim * .22 * sky)[:, None] * v(.8, .95, 1.2)
    out = out / (1 + out * .22)
    image = np.zeros((SIZE * SIZE, 4), np.float32)
    image[hit, :3] = np.clip(out, 0, 1) ** (1 / 2.2)
    image[hit, 3] = 1
    icon = Image.fromarray((image.reshape(SIZE, SIZE, 4) * 255 + .5).astype(np.uint8), "RGBA")
    alpha = icon.getchannel("A").filter(ImageFilter.MinFilter(3))
    icon.putalpha(alpha)
    # A thin dark edge, like the painted buildings have.
    edge = Image.new("RGBA", icon.size, (64, 34, 18, 255))
    edge.putalpha(alpha.filter(ImageFilter.GaussianBlur(2.6)).point(lambda a: min(255, max(0, (a - 22) * 5))))
    edge.alpha_composite(icon)
    small = edge.convert("RGBa").resize((OUT, OUT), Image.Resampling.LANCZOS).convert("RGBA")
    small.crop(small.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()).save(PARTS / f"icon_{name}.png")
    return name


if __name__ == "__main__":
    with ProcessPoolExecutor(max_workers=6) as pool:
        for done in pool.map(render, sys.argv[1:] or MODELS):
            print(done)
