"""Draws the original placeholder art and packs it into libGDX atlases.

Needs Python 3 and Pillow (pip install pillow). Run from anywhere:
    python tools/generate_placeholder_art.py

Sizes are in world units and must match FarmSprite.kt. Colours are saved with
premultiplied alpha, so sprites keep clean edges when mipmaps shrink them.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

OUT = Path(__file__).resolve().parent.parent / "android/src/main/assets/placeholder"
SCALES = {"1x": 1.0, "1.5x": 1.5, "2x": 2.0}
SMOOTH = 4  # draw this many times larger, then shrink for smooth edges
PADDING = 8
PAGE_SIZES = [(512, 512), (1024, 512), (1024, 1024), (2048, 1024), (2048, 2048)]
SHADOW = (0, 0, 0, 70)


class Canvas:
    def __init__(self, width, height, scale):
        self.size = (round(width * scale), round(height * scale))
        self.k = scale * SMOOTH
        self.image = Image.new("RGBA", (self.size[0] * SMOOTH, self.size[1] * SMOOTH))
        self.draw = ImageDraw.Draw(self.image)

    def poly(self, color, *points):
        self.draw.polygon([(x * self.k, y * self.k) for x, y in points], fill=color)

    def oval(self, color, cx, cy, rx, ry):
        k = self.k
        self.draw.ellipse([(cx - rx) * k, (cy - ry) * k, (cx + rx) * k, (cy + ry) * k], fill=color)

    def rect(self, color, x0, y0, x1, y1):
        k = self.k
        self.draw.rectangle([x0 * k, y0 * k, x1 * k, y1 * k], fill=color)

    def line(self, color, width, *points):
        self.draw.line([(x * self.k, y * self.k) for x, y in points], fill=color, width=max(1, round(width * self.k)))

    def finish(self, blur=0):
        image = self.image
        if blur:
            image = image.filter(ImageFilter.GaussianBlur(blur * self.k))
        small = image.convert("RGBa").resize(self.size, Image.Resampling.BOX)
        return Image.frombytes("RGBA", self.size, small.tobytes())


def tile(c, color, marks, mark_color):
    # 2 units larger than a tile on each side, so no gaps show between tiles.
    c.poly(color, (66, 0), (132, 34), (66, 68), (0, 34))
    for points in marks:
        c.line(mark_color, 2, *points)


def grass_a(c):
    tile(c, "#6DB650", [[(40, 34), (43, 29)], [(84, 44), (87, 39)], [(70, 18), (73, 13)]], "#83C865")


def grass_b(c):
    tile(c, "#65AD49", [[(52, 46), (55, 41)], [(92, 30), (95, 25)]], "#7BC05D")


def soil(c):
    rows = [[(66 - 66 * t + 6, 34 * t + 3), (132 - 66 * t - 6, 34 + 34 * t - 3)] for t in (0.2, 0.4, 0.6, 0.8)]
    tile(c, "#8A5A36", rows, "#744828")


PLANTS = [(32, 42), (20, 48), (44, 48), (32, 54)]


def crop(c, plant):
    c.oval(SHADOW, 32, 49, 22, 10)
    for x, y in PLANTS:
        plant(c, x, y)


def wheat(c, x, y):
    for lean in (-4, 0, 4):
        c.line("#C99A2E", 1.6, (x, y), (x + lean, y - 24))
        c.oval("#F0C94B", x + lean, y - 27, 2.6, 6)


def corn(c, x, y):
    c.line("#3F8F3A", 2.5, (x, y), (x, y - 34))
    c.poly("#57AB4B", (x, y - 8), (x - 10, y - 22), (x - 2, y - 14))
    c.poly("#57AB4B", (x, y - 12), (x + 10, y - 26), (x + 2, y - 18))
    c.oval("#F6D743", x + 2, y - 24, 3, 7)


def carrot(c, x, y):
    c.oval("#F08A2C", x, y - 2, 4, 4)
    for lean in (-7, 0, 7):
        c.poly("#4FA645", (x - 2, y - 4), (x + lean, y - 19), (x + 2, y - 4))


def tomato(c, x, y):
    c.oval("#3E8E41", x, y - 11, 9, 11)
    for dx, dy in ((-4, -8), (4, -12), (0, -17)):
        c.oval("#E2452F", x + dx, y + dy, 3.2, 3.2)


def cabbage(c, x, y):
    c.oval("#6BB36A", x, y - 5, 10, 8)
    c.oval("#A6DC8E", x, y - 7, 6.5, 5.5)


def pumpkin(c, x, y):
    c.oval("#D9701E", x, y - 6, 10, 8)
    c.oval("#F08C32", x, y - 6, 5, 8)
    c.line("#4F7D34", 2.5, (x, y - 13), (x + 2, y - 18))


def round_tree(c, fruit):
    c.oval(SHADOW, 56, 128, 34, 14)
    c.poly("#7B5233", (50, 130), (52, 84), (60, 84), (62, 130))
    for x, y, r in ((36, 74, 24), (76, 74, 24), (56, 80, 26)):
        c.oval("#3C8A3C", x, y, r, r * 0.9)
    for x, y, r in ((44, 50, 25), (68, 52, 24), (56, 36, 24)):
        c.oval("#52A84C", x, y, r, r * 0.9)
    c.oval("#74C265", 47, 32, 11, 8)
    for x, y in ((34, 60), (56, 56), (78, 62), (46, 82), (68, 84), (62, 34), (40, 42)):
        c.oval(fruit, x, y, 4.5, 4.5)


def pine_tree(c):
    c.oval(SHADOW, 56, 128, 30, 12)
    c.rect("#6B452B", 51, 108, 61, 130)
    for top, bottom, half in ((62, 116, 38), (36, 86, 31), (10, 56, 23)):
        c.poly("#2F7350", (56, top), (56 + half, bottom), (56, bottom + 8), (56 - half, bottom))
        c.poly("#3F8C62", (56, top), (56, bottom + 8), (56 - half, bottom))


def legs(c, frame, color, xs, top, bottom=45):
    for index, x in enumerate(xs):
        step = (2.5 if (index + frame // 2) % 2 else -2.5) if frame % 2 else 0
        c.line(color, 3.5, (x, top), (x + step, bottom))


BOB = (0, -2, 0, -2)


def chicken(c, frame):
    b = BOB[frame]
    c.oval(SHADOW, 32, 45, 13, 5)
    legs(c, frame, "#E39A2D", (29, 35), 38)
    c.oval("#FFFFFF", 32, 33 + b, 13, 10)
    c.poly("#E8E4DA", (21, 32 + b), (12, 21 + b), (26, 26 + b))
    c.oval("#FFFFFF", 43, 22 + b, 6.5, 6.5)
    c.oval("#DE3B32", 42, 15 + b, 3.5, 3)
    c.poly("#F2A531", (48, 21 + b), (55, 24 + b), (48, 26 + b))
    c.oval("#222222", 45, 21 + b, 1.3, 1.3)


def cow(c, frame):
    b = BOB[frame]
    c.oval(SHADOW, 31, 45, 23, 6)
    legs(c, frame, "#5B4636", (17, 24, 36, 43), 34)
    c.oval("#F7F1E6", 30, 27 + b, 20, 12)
    c.oval("#5B4636", 23, 23 + b, 7, 5.5)
    c.oval("#5B4636", 37, 30 + b, 5.5, 4.5)
    c.oval("#F7F1E6", 51, 18 + b, 8, 8)
    c.oval("#EFA9A0", 55, 22 + b, 5, 4)
    c.poly("#D8C7A4", (45, 12 + b), (43, 5 + b), (49, 10 + b))
    c.oval("#222222", 52, 15 + b, 1.4, 1.4)


def sheep(c, frame):
    b = BOB[frame]
    c.oval(SHADOW, 31, 45, 20, 6)
    legs(c, frame, "#4A4148", (21, 27, 36, 42), 35)
    for x, y, r in ((20, 28, 9), (30, 23, 11), (40, 27, 10), (30, 31, 12)):
        c.oval("#F2EFEA", x, y + b, r, r * 0.85)
    c.oval("#4A4148", 50, 22 + b, 6.5, 7.5)
    c.oval("#F2EFEA", 48, 15 + b, 6, 4)
    c.oval("#FFFFFF", 52, 21 + b, 1.4, 1.4)


def house(c, left, right, roof_left, roof_right, half, wall, roof):
    x, y = 64, 112
    c.poly(SHADOW, (x, y - 30), (x + 62, y + 1), (x, y + 32), (x - 62, y + 1))
    c.poly(left, (x - half, y), (x, y + half / 2), (x, y + half / 2 - wall), (x - half, y - wall))
    c.poly(right, (x, y + half / 2), (x + half, y), (x + half, y - wall), (x, y + half / 2 - wall))
    e = half + 5
    top = (x, y - wall - roof)
    c.poly(roof_left, (x - e, y - wall + 2), (x, y + e / 2 - wall + 2), top)
    c.poly(roof_right, (x, y + e / 2 - wall + 2), (x + e, y - wall + 2), top)


def wall_panel(c, color, side, start, end, bottom, top, half):
    """A door or window. start and end run from 0 (centre) to 1 (outer corner)."""
    x, y = 64, 112
    points = []
    for t, h in ((start, bottom), (end, bottom), (end, top), (start, top)):
        points.append((x + side * half * t, y + half / 2 * (1 - t) - h))
    c.poly(color, *points)


def barn(c):
    house(c, "#A83A32", "#C94B3F", "#5C4A44", "#75605A", 52, 44, 44)
    wall_panel(c, "#F3E7D3", 1, 0.22, 0.78, 0, 34, 52)
    wall_panel(c, "#8C2F29", 1, 0.28, 0.72, 0, 30, 52)
    wall_panel(c, "#F3E7D3", -1, 0.35, 0.65, 16, 32, 52)


def cottage(c):
    house(c, "#D9C49A", "#F1DFB8", "#2F6E8C", "#3F88A8", 46, 38, 40)
    wall_panel(c, "#7B5233", 1, 0.3, 0.6, 0, 27, 46)
    wall_panel(c, "#8FD0E6", -1, 0.2, 0.42, 13, 27, 46)
    wall_panel(c, "#8FD0E6", -1, 0.58, 0.8, 13, 27, 46)


def silo(c):
    c.oval(SHADOW, 66, 114, 42, 20)
    c.oval("#9AA7AD", 64, 114, 30, 14)
    c.rect("#9AA7AD", 34, 42, 94, 114)
    c.rect("#B8C4C9", 42, 42, 72, 122)
    c.rect("#D3DDE0", 48, 42, 58, 124)
    for y in (58, 78, 98):
        c.line("#87949A", 1.5, (34, y), (46, y + 9), (64, y + 12), (82, y + 9), (94, y))
    c.oval("#C4574B", 64, 42, 32, 28)
    c.oval("#D9756A", 55, 32, 13, 9)


def cloud(c):
    for x, y, rx, ry in ((92, 68, 56, 30), (150, 58, 58, 34), (186, 74, 44, 24), (120, 80, 60, 24)):
        c.oval((20, 40, 60, 62), x, y, rx, ry)


def sprites(scale):
    result = {}

    def add(name, width, height, paint, *args, blur=0):
        canvas = Canvas(width, height, scale)
        paint(canvas, *args)
        result[name] = canvas.finish(blur)

    add("ground_grass_a", 132, 68, grass_a)
    add("ground_grass_b", 132, 68, grass_b)
    add("ground_soil", 132, 68, soil)
    for plant in (wheat, corn, carrot, tomato, cabbage, pumpkin):
        add(f"crop_{plant.__name__}", 64, 64, crop, plant)
    add("tree_apple", 112, 144, round_tree, "#E03C31")
    add("tree_orange", 112, 144, round_tree, "#F59A23")
    add("tree_pine", 112, 144, pine_tree)
    for animal in (chicken, cow, sheep):
        for frame in range(4):
            add(f"animal_{animal.__name__}_{frame}", 64, 56, animal, frame)
    for building in (barn, cottage, silo):
        add(f"building_{building.__name__}", 128, 144, building)
    add("cloud_shadow", 256, 128, cloud, blur=5)
    return result


def pack(images, width, height):
    """Places images in rows, tallest first. Returns None if they do not fit."""
    places, x, y, row = {}, PADDING, PADDING, 0
    for name, image in sorted(images.items(), key=lambda item: (-item[1].height, item[0])):
        if x + image.width + PADDING > width:
            x, y, row = PADDING, y + row + PADDING, 0
        if x + image.width + PADDING > width or y + image.height + PADDING > height:
            return None
        places[name] = (x, y)
        x += image.width + PADDING
        row = max(row, image.height)
    return places


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for label, scale in SCALES.items():
        images = sprites(scale)
        for width, height in PAGE_SIZES:
            places = pack(images, width, height)
            if places:
                break
        else:
            raise SystemExit(f"The {label} sprites do not fit on one page")
        page = Image.new("RGBA", (width, height))
        lines = [f"farm_{label}.png", f"size:{width},{height}", "format:RGBA8888",
                 "filter:MipMapLinearNearest,Linear", "repeat:none", "pma:true"]
        for name in sorted(places):
            x, y = places[name]
            page.paste(images[name], (x, y))
            lines += [name, f"bounds:{x},{y},{images[name].width},{images[name].height}"]
        page.save(OUT / f"farm_{label}.png", optimize=True)
        (OUT / f"farm_{label}.atlas").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
        print(f"{label}: {width}x{height}, {len(places)} images")
    Image.new("RGBA", (4, 4), "white").save(OUT / "white.png")


if __name__ == "__main__":
    main()
