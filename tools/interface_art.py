"""Draws the glass bars, buttons, windows, level badge and level-up pieces.

Used by generate_farm_art.py. Sizes are in screen units; everything is drawn
four times larger and then made smaller, so edges are smooth.
"""
import math
import random

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

SMOOTH = 4


def color(value, alpha=255):
    return (*(int(value[i:i + 2], 16) for i in (1, 3, 5)), alpha)


class Sheet:
    def __init__(self, scale, width, height):
        self.k = scale * SMOOTH
        self.small = (round(width * scale), round(height * scale))
        self.size = (self.small[0] * SMOOTH, self.small[1] * SMOOTH)
        self.width, self.height = width, height
        self.page = Image.new("RGBA", self.size)

    # Shapes are masks, so they can be filled, shaded and cut in many ways.
    def box(self, inset, radius, top=0.0, bottom=0.0):
        mask = Image.new("L", self.size)
        k = self.k
        ImageDraw.Draw(mask).rounded_rectangle(
            [inset * k, (inset + top) * k, self.size[0] - inset * k - 1, self.size[1] - (inset + bottom) * k - 1], max(0, radius) * k, fill=255)
        return mask

    def shape(self, points):
        mask = Image.new("L", self.size)
        ImageDraw.Draw(mask).polygon([(x * self.k, y * self.k) for x, y in points], fill=255)
        return mask

    def round_off(self, mask, r):
        """Softens the corners of a shape."""
        return mask.filter(ImageFilter.GaussianBlur(r * self.k)).point(lambda v: max(0, min(255, (v - 118) * 13)))

    def grow(self, mask, r):
        soft = mask.filter(ImageFilter.GaussianBlur(r * self.k * .7))
        return soft.point(lambda v: max(0, min(255, (v - 24) * 12)))

    def fill(self, mask, *stops, x=False):
        """Fills from top to bottom (or left to right) with colours spread evenly over the shape."""
        area = mask.getbbox()
        if not area:
            return
        values = np.array(stops, dtype=float)
        n = area[2] - area[0] if x else area[3] - area[1]
        at = np.linspace(0, len(stops) - 1, n) if len(stops) > 1 else np.zeros(n)
        line = np.stack([np.interp(at, range(len(stops)), values[:, c]) for c in range(4)], 1)
        w, h = area[2] - area[0], area[3] - area[1]
        block = np.broadcast_to(line[None, :, :] if x else line[:, None, :], (h, w, 4)).round().astype(np.uint8)
        layer = Image.new("RGBA", self.size)
        layer.paste(Image.fromarray(block.copy(), "RGBA"), area[:2])
        layer.putalpha(ImageChops.multiply(layer.getchannel("A"), mask))
        self.page.alpha_composite(layer)

    def blur(self, mask, r, dy=0.0):
        return ImageChops.offset(mask.filter(ImageFilter.GaussianBlur(r * self.k)), 0, round(dy * self.k))

    def done(self, anchor=(0, 0)):
        small = self.page.convert("RGBa").resize(self.small, Image.Resampling.BOX)
        return Image.frombytes("RGBA", self.small, small.tobytes()), anchor


def glass(scale):
    s = Sheet(scale, 56, 56)
    s.fill(s.box(0, 17), color("#1E2A1C", 70))
    s.fill(s.box(1, 16), color("#FFFFFF", 225), color("#DDE6DA", 150))
    s.fill(s.box(3.2, 14), color("#5B665C", 255), color("#3C463F", 255))
    # Glass lets some of the farm through.
    alpha = np.array(s.page.getchannel("A"), dtype=float)
    inside = np.array(s.box(3.2, 14), dtype=float) / 255
    s.page.putalpha(Image.fromarray((alpha * (1 - inside) + 196 * inside).round().astype(np.uint8)))
    s.fill(s.box(4.4, 12.5, bottom=26), color("#FFFFFF", 62), color("#FFFFFF", 14))
    return s.done()


def bar(scale):
    s = Sheet(scale, 36, 34)
    s.fill(s.box(0, 14), color("#FFFFFF", 90))
    s.fill(s.box(1.2, 13), color("#1D2723", 235), color("#39463F", 235))
    return s.done()


def bar_fill(scale):
    s = Sheet(scale, 30, 28)
    s.fill(s.box(0, 12), color("#0F7F80"))
    s.fill(s.box(1, 11, bottom=1.5), color("#45E0CC"), color("#1CA7A2"))
    s.fill(s.box(3, 8, bottom=12), color("#FFFFFF", 150), color("#FFFFFF", 40))
    return s.done()


def button(scale, rim, light, dark, lip):
    s = Sheet(scale, 60, 60)
    s.fill(s.box(0, 19), color(rim[0]), color(rim[1]))
    s.fill(s.box(2.4, 17), color(lip))
    s.fill(s.box(2.4, 17, bottom=4.5), color(light), color(dark))
    s.fill(s.box(5, 14, bottom=26), color("#FFFFFF", 135), color("#FFFFFF", 38))
    return s.done()


def paper(scale):
    s = Sheet(scale, 96, 96)
    s.fill(s.box(0, 27), color("#7A4522"))
    s.fill(s.box(1.6, 25.5), color("#E2A66B"), color("#A9693A"))
    s.fill(s.box(3.6, 23.5), color("#C98549"), color("#B87440"), color("#9D5F33"))
    s.fill(s.box(12.4, 16), color("#6E3D1E", 150))
    s.fill(s.box(13.6, 15), color("#FFFDF6"), color("#FBF1DC"), color("#F3E3C3"))
    return s.done()


def card(scale, rim, inside, glow=None):
    s = Sheet(scale, 52, 52)
    s.fill(s.box(0, 13), color(rim[0]), color(rim[1]))
    s.fill(s.box(2, 11), color(inside[0]), color(inside[1]))
    if glow:
        s.fill(s.box(4, 9), color(glow, 70), color(glow, 0))
    return s.done()


def slot(scale, rim, inside):
    s = Sheet(scale, 60, 60)
    s.fill(s.box(0, 16), color(rim[1]))
    s.fill(s.box(1, 15), color(rim[0]), color(rim[1]))
    s.fill(s.box(4, 12), color(inside[0]), color(inside[1]))
    s.fill(s.box(5, 11, bottom=32), color("#FFFFFF", 110), color("#FFFFFF", 20))
    return s.done()


def plaque(scale):
    s = Sheet(scale, 64, 62)
    s.fill(s.box(0, 18), color("#8A4B0C"))
    s.fill(s.box(1.6, 16.5), color("#FFF0A0"), color("#E79A1C"))
    s.fill(s.box(4.4, 14), color("#F9BE3A"), color("#E8951B"))
    s.fill(s.box(5.6, 12.5, bottom=26), color("#FFFFFF", 105), color("#FFFFFF", 25))
    return s.done()


def wing(cx, cy, side, size, count=5):
    """Feathers from the longest at the top to the shortest at the bottom."""
    feathers = []
    for i in range(count):
        angle = math.radians(58 - i * 21)
        length = size * (1 - i * .13)
        wide = size * .125
        ox, oy = cx, cy + i * size * .105
        dx, dy = math.cos(angle) * side, -math.sin(angle)
        nx, ny = -dy, dx
        points = []
        for t in np.linspace(0, 1, 13):
            half = wide * math.sin(math.pi * min(1, t * .62 + .3)) ** .8 * (1 if t < .92 else .62)
            points.append((ox + dx * length * t + nx * half - side * t * t * size * .05, oy + dy * length * t + ny * half))
        for t in np.linspace(1, 0, 13):
            half = wide * math.sin(math.pi * min(1, t * .62 + .3)) ** .8 * (1 if t < .92 else .62)
            points.append((ox + dx * length * t - nx * half - side * t * t * size * .05, oy + dy * length * t - ny * half))
        feathers.append(points)
    return feathers


def feathers(s, cx, cy, size, light, dark, edge):
    for side in (-1, 1):
        for points in reversed(wing(cx[0 if side < 0 else 1], cy, side, size)):
            mask = s.round_off(s.shape(points), .7)
            s.fill(s.grow(mask, 1.3), color(edge))
            s.fill(mask, color(light), color(dark))


def hexagon(cx, cy, r):
    return [(cx + r * math.sin(math.radians(60 * i)), cy - r * math.cos(math.radians(60 * i))) for i in range(6)]


def badge(scale):
    s = Sheet(scale, 124, 104)
    feathers(s, (34, 90), 50, 38, "#FFFFFF", "#B9D3DA", "#4B7381")
    for r, soft, stops in ((46, 4, ("#2F5F6B",)), (44, 3.5, ("#FFFFFF", "#A9C3CB")), (37.5, 3, ("#17626B",)), (36, 3, ("#3FD6CB", "#13888F"))):
        s.fill(s.round_off(s.shape(hexagon(62, 52, r)), soft), *map(color, stops))
    s.fill(ImageChops.multiply(s.round_off(s.shape(hexagon(62, 52, 33)), 3), s.shape([(0, 0), (124, 0), (124, 36), (0, 56)])), color("#FFFFFF", 120), color("#FFFFFF", 20))
    return s.done((62, 52))


def star_points(cx, cy, r, inner=.52):
    return [(cx + (r if i % 2 == 0 else r * inner) * math.sin(math.pi * i / 5), cy - (r if i % 2 == 0 else r * inner) * math.cos(math.pi * i / 5)) for i in range(10)]


def big_star(scale):
    s = Sheet(scale, 260, 150)
    feathers(s, (84, 176), 82, 84, "#FFF3A8", "#E99A1B", "#9A560C")
    star = s.round_off(s.shape(star_points(130, 80, 74)), 5)
    s.fill(s.blur(star, 5, 5), color("#3A1D00", 110))
    s.fill(s.grow(star, 2), color("#9A560C"))
    s.fill(star, color("#FFF6B8"), color("#F2A51E"))
    s.fill(s.round_off(s.shape(star_points(130, 80, 60)), 4), color("#FFD94F"), color("#F09413"))
    s.fill(ImageChops.multiply(s.round_off(s.shape(star_points(130, 80, 56)), 4), s.shape([(0, 0), (260, 0), (260, 52), (0, 92)])), color("#FFFFFF", 130), color("#FFFFFF", 25))
    return s.done((130, 75))


def ribbon(scale):
    s = Sheet(scale, 620, 134)
    def band(x0, x1, y0, y1, bend, center=310):
        def dip(x):
            return bend * ((x - center) / 280) ** 2
        xs = np.linspace(x0, x1, 40)
        return [(x, y0 + dip(x)) for x in xs] + [(x, y1 + dip(x)) for x in xs[::-1]]
    for side in (0, 1):
        def m(points):
            return [(620 - x, y) for x, y in points] if side else points
        tail = s.round_off(s.shape(m([(4, 52), (112, 40), (112, 118), (4, 130), (34, 90)])), 1.5)
        s.fill(s.grow(tail, 1.6), color("#8A4B0C"))
        s.fill(tail, color("#F3AE33"), color("#C9780F"))
        fold = s.shape(m([(58, 102), (112, 96), (112, 124)]))
        s.fill(fold, color("#8A4B0C"))
    face = s.round_off(s.shape(band(58, 562, 8, 98, 14)), 2)
    s.fill(s.blur(face, 4, 5), color("#3A1D00", 90))
    s.fill(s.grow(face, 1.8), color("#8A4B0C"))
    s.fill(face, color("#FFE98A"), color("#F9BC36"), color("#E8941A"))
    s.fill(s.shape(band(62, 558, 13, 16, 14)), color("#FFFBD8", 220))
    s.fill(s.shape(band(62, 558, 90, 93, 14)), color("#FFE07A", 200))
    s.fill(s.shape(band(62, 558, 18, 50, 14)), color("#FFFFFF", 70), color("#FFFFFF", 10))
    return s.done((310, 67))


def new_tag(scale):
    s = Sheet(scale, 76, 34)
    body = s.round_off(s.shape([(2, 3), (74, 3), (66, 17), (74, 31), (2, 31)]), 1)
    s.fill(s.grow(body, 1.2), color("#7E1512"))
    s.fill(body, color("#F4574A"), color("#C9261F"))
    return s.done((38, 17))


def gear(scale):
    s = Sheet(scale, 48, 48)
    points = []
    for i in range(8):
        for offset, r in ((-16, 16.5), (-10, 21.5), (10, 21.5), (16, 16.5)):
            a = math.radians(i * 45 + offset)
            points.append((24 + r * math.sin(a), 24 - r * math.cos(a)))
    mask = s.round_off(s.shape(points), .9)
    hole = Image.new("L", s.size)
    k = s.k
    ImageDraw.Draw(hole).ellipse([16.5 * k, 16.5 * k, 31.5 * k, 31.5 * k], fill=255)
    mask = ImageChops.subtract(mask, hole)
    s.fill(s.blur(mask, 1.2, 1.6), color("#101812", 150))
    s.fill(mask, color("#FFFFFF"), color("#CBD8DA"))
    return s.done((24, 24))


def confetti(scale, shade, dark, seed):
    s = Sheet(scale, 26, 26)
    turn = random.Random(seed).uniform(0, math.pi)
    def curl(t):
        x, y = -10 + 20 * t, 4.5 * math.sin(t * 5)
        return 13 + x * math.cos(turn) - y * math.sin(turn), 13 + x * math.sin(turn) + y * math.cos(turn)
    points = [curl(t) for t in np.linspace(0, 1, 24)]
    n = (-math.sin(turn) * 2.7, math.cos(turn) * 2.7)
    strip = points + [(x + n[0], y + n[1]) for x, y in points[::-1]]
    s.fill(s.shape(strip), color(shade), color(dark), color(shade))
    return s.done((13, 13))


def sparkle(scale):
    s = Sheet(scale, 34, 34)
    points = [(17 + (16 if i % 2 == 0 else 3.2) * math.sin(math.pi * i / 4), 17 - (16 if i % 2 == 0 else 3.2) * math.cos(math.pi * i / 4)) for i in range(8)]
    mask = s.shape(points)
    s.fill(s.blur(mask, 2.4), color("#FFD75A", 200))
    s.fill(mask, color("#FFFDE8"))
    return s.done((17, 17))


def rays(scale):
    """Light behind the star. Soft, so half the size is enough."""
    n = round(260 * scale)
    y, x = np.mgrid[0:n, 0:n]
    x, y = (x - n / 2) / (n / 2), (y - n / 2) / (n / 2)
    far = np.hypot(x, y)
    beam = .5 + .5 * np.cos(np.arctan2(y, x) * 14)
    alpha = np.clip(1 - far, 0, 1) ** 1.3 * (.35 + .65 * beam ** 2) * 215
    data = np.zeros((n, n, 4), dtype=np.uint8)
    data[..., :3] = (255, 236, 150)
    data[..., 3] = alpha
    image = Image.fromarray(data, "RGBA")
    return Image.frombytes("RGBA", image.size, image.convert("RGBa").tobytes()), (130, 130)


def interface(scale):
    # The large level-up pieces are smooth and rarely seen, so one size is enough. It keeps the page small.
    large = min(scale, 1.0)
    return {
        "ui_glass": glass(scale),
        "ui_bar": bar(scale),
        "ui_fill": bar_fill(scale),
        "ui_paper": paper(scale),
        "ui_title": plaque(scale),
        "ui_card": card(scale, ("#EBD9B4", "#D8BE8C"), ("#FFFFFF", "#FFF6E2")),
        "ui_card_gold": card(scale, ("#FFD964", "#DE9A22"), ("#FFF3C4", "#FFD978"), "#FFFFFF"),
        "ui_card_violet": card(scale, ("#C79BFF", "#8B4FD6"), ("#F1E2FF", "#CDA6FA"), "#FFFFFF"),
        "ui_slot": slot(scale, ("#FFFFFF", "#C9B48C"), ("#FFF9EA", "#EED9AE")),
        "ui_slot_on": slot(scale, ("#FFF3A0", "#F0A51E"), ("#FFF7CF", "#FFD86A")),
        "ui_green": button(scale, ("#E9FFC0", "#2C6E14"), "#7FDB3E", "#3FA51F", "#2B7D14"),
        "ui_red": button(scale, ("#FFD9C8", "#7E1F14"), "#FF7A5C", "#D9402B", "#A32A1B"),
        "ui_grey": button(scale, ("#EDEAE2", "#77726A"), "#C6C1B7", "#9C968C", "#7C766D"),
        "ui_badge": badge(scale),
        "ui_gear": gear(scale),
        "ui_star": big_star(large),
        "ui_ribbon": ribbon(large),
        "ui_new": new_tag(scale),
        "ui_rays": rays(large * .5),
        "sparkle": sparkle(scale),
        "confetti_a": confetti(scale, "#FF6B5E", "#C93A30", 1),
        "confetti_b": confetti(scale, "#4FC3FF", "#1E7FC2", 2),
        "confetti_c": confetti(scale, "#FFD24A", "#D9931A", 3),
        "confetti_d": confetti(scale, "#5FD98A", "#23985A", 4),
    }
