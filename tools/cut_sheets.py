"""Cuts the sheets with several whole pictures (tools/source) into single parts (tools/parts).

The sheets have a cream paper, a soft shadow below each picture and a name. All of that is removed.
Writes the ground points to parts/anchors.json and the places of the legs to parts/legs.json.
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

HERE = Path(__file__).parent
PARTS = HERE / "parts"

# Sheet: size of the parts compared to the sheet, then name: left, top, right, bottom on the sheet.
SHEETS = {
    "cow_breeds": (0.55, {
        "cow_brown_swiss": (30, 235, 366, 560), "cow_ayrshire": (366, 235, 694, 560),
        "cow_red_chittagong": (694, 235, 978, 560), "cow_highland": (970, 235, 1310, 560)}),
    "sheep_breeds": (0.44, {
        "sheep_dorset": (40, 240, 360, 560), "sheep_texel": (366, 240, 684, 560),
        "sheep_jacob": (690, 240, 985, 560), "sheep_valais_blacknose": (985, 240, 1300, 560)}),
    "goat_breeds": (0.46, {
        "goat_saanen": (95, 40, 410, 343), "goat_alpine": (515, 40, 830, 343), "goat_nubian": (925, 40, 1240, 343),
        "goat_boer": (95, 398, 410, 676), "goat_black_bengal": (515, 398, 830, 676), "goat_nigerian_dwarf": (940, 398, 1240, 676)}),
    "horse_breeds": (0.63, {
        "horse_quarter_horse": (85, 40, 425, 340), "horse_morgan": (505, 40, 845, 340), "horse_appaloosa": (915, 40, 1255, 340),
        "horse_clydesdale": (85, 390, 430, 692), "horse_friesian": (505, 390, 845, 692), "horse_akhal_teke": (915, 390, 1255, 692)}),
    "rabbit_breeds": (0.5, {
        "rabbit_satin_angora": (945, 50, 1250, 343),
        "rabbit_german_angora": (95, 398, 425, 676), "rabbit_jersey_wooly": (545, 430, 820, 676)}),
    "angora_breeds": (0.42, {
        "rabbit_giant_angora": (45, 110, 492, 600), "rabbit_english_angora": (510, 195, 884, 600), "rabbit_french_angora": (910, 195, 1284, 600)}),
    "chicken_breeds": (0.61, {
        "chicken_plymouth_rock": (65, 195, 365, 565), "chicken_sussex": (385, 195, 690, 565),
        "chicken_silkie": (695, 195, 995, 565), "chicken_ayam_cemani": (1000, 195, 1315, 565)}),
    "animal_homes": (1.25, {"goat_house": (40, 195, 460, 560), "stable": (475, 170, 940, 565)}),
    "animal_homes ": (0.9, {"rabbit_hutch": (945, 235, 1310, 560)}),
    "animal_goods": (0.38, {"icon_goat_milk": (165, 145, 385, 575)}),
    "animal_goods ": (0.41, {"icon_horsehair": (475, 180, 880, 560), "icon_angora_wool": (905, 195, 1290, 540)}),
}

# Paper that can be seen through a picture, such as between the wires of the bottle
HOLES = {"icon_goat_milk", "icon_horsehair", "goat_house", "stable", "rabbit_hutch"}

# The shadow has a harder edge at the feet, so more counts as shadow in this lower share of a picture.
FEET = {"cow": 0.3, "sheep": 0.3, "goat": 0.36, "horse": 0.42, "rabbit": 0.3, "chicken": 0.2, "icon": 1.0}

# Light coats: here a piece in the colour of the paper may be part of the animal.
LIGHT = {"horse_appaloosa", "sheep_dorset", "sheep_texel", "sheep_valais_blacknose", "goat_saanen", "goat_boer", "rabbit_giant_angora", "rabbit_english_angora", "rabbit_french_angora", "rabbit_german_angora",
         "chicken_sussex", "chicken_silkie", "chicken_plymouth_rock", "icon_angora_wool"}

# Dark coats: here every light place at the edge is paper, also between feathers and hairs.
DARK = {"chicken_ayam_cemani", "horse_friesian", "horse_morgan", "horse_quarter_horse", "horse_akhal_teke", "goat_black_bengal", "goat_alpine",
        "goat_nubian", "cow_red_chittagong", "cow_highland", "rabbit_satin_angora", "rabbit_jersey_wooly"}

# Where the hooves are so wide that they are not found
FRONT_LEGS = {"horse_clydesdale": [0.285, 0.39], "horse_friesian": [0.265, 0.355], "horse_akhal_teke": [0.27, 0.355]}

# Where the legs start: share of the height, from the top
HIPS = {"cow": 0.62, "sheep": 0.68, "goat": 0.66, "horse": 0.62, "rabbit": 0.8, "chicken": 0.8}


# Where a building stands: share of its height, from the bottom
STANDS = {"goat_house": 0.30, "stable": 0.27, "rabbit_hutch": 0.23}


def spread(seed, free):
    """Everything in [free] that is connected with [seed]. Fills whole rows and columns at once, which is quick."""
    seen = seed & free
    while True:
        before = seen.sum()
        for turned in (False, True):
            f, s = (free.T, seen.T) if turned else (free, seen)
            blocked = ~f
            blocked[:, 0] = True
            runs = np.cumsum(blocked.ravel()).reshape(f.shape)
            # The first place of a row starts a new run even if it is free.
            hit = np.zeros(runs.max() + 1, bool)
            hit[runs[s]] = True
            s = f & hit[runs]
            seen = s.T if turned else s
        if seen.sum() == before:
            return seen


def largest(mask):
    """Only the biggest connected piece, without specks of the paper."""
    left, best = mask.copy(), np.zeros_like(mask)
    while left.sum() > best.sum():
        seed = np.zeros_like(mask)
        ys, xs = np.nonzero(left)
        seed[ys[len(ys) // 2], xs[len(ys) // 2]] = True
        piece = spread(seed, left)
        if piece.sum() > best.sum():
            best = piece
        left &= ~piece
    return best


def cut(sheet, box, name):
    part = np.asarray(sheet.crop(box).convert("RGB")).astype(np.float32)
    paper = np.median(np.concatenate([part[0], part[:, 0], part[:, -1]]), 0)
    soft = np.asarray(Image.fromarray(part.astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.8))).astype(np.float32)
    # A shadow is darker paper: the same colour with less light, and without edges.
    light = (soft / paper).mean(2)
    tint = np.abs(soft / paper - light[..., None]).max(2)
    grey = soft.mean(2)
    edge = np.hypot(np.gradient(grey, axis=0), np.gradient(grey, axis=1))
    paperlike = (light > 0.62) & (light < 1.06) & (tint < 0.075) & (edge < 3.4)
    rows = np.nonzero((light < 0.6).any(1))[0]
    bottom, high = rows[-1], rows[-1] - rows[0]
    shadow = (light > 0.72) & (light < 1.06) & (tint < 0.02 + 0.17 * (1 - np.minimum(light, 1))) & (edge < 9)
    feet_from = 0.2 if name == "icon_angora_wool" else FEET.get(name.split("_")[0], 0)
    shadow[:max(0, int(bottom - high * feet_from))] = False
    if name == "icon_angora_wool":  # its shadow lies only to the right
        shadow[:, :shadow.shape[1] * 3 // 4] = False
    paperlike |= shadow
    border = np.zeros_like(paperlike)
    border[0] = border[-1] = border[:, 0] = border[:, -1] = True
    outside = spread(border, paperlike)
    if name == "icon_horsehair":
        outside = paperlike
    elif name in HOLES:
        clear = (np.abs(soft - paper).max(2) < 7) & (edge < 2)
        if name == "icon_goat_milk":  # the milk itself has the colour of the paper
            clear[int(rows[0] + high * 0.33):] = False
        outside |= clear
    elif not name.startswith("icon_"):
        # Paper that shows between the legs or behind the tail
        clear = (np.abs(soft - paper).max(2) < 6) & (edge < 2)
        if name in LIGHT:
            clear[:int(bottom - high * (0.2 if name.startswith("chicken") else 0.3))] = False
        clear = np.asarray(Image.fromarray(clear).convert("L").filter(ImageFilter.MinFilter(3))) > 0
        if name not in LIGHT or name.startswith("chicken"):
            outside |= spread(clear, paperlike)
    if name in DARK:
        outside = spread(outside, outside | ((light > 0.8) & (tint < 0.06)))
    # The edge of a picture is steep, so the flood stops a little before it.
    solid = Image.fromarray((~outside * 255).astype(np.uint8)).filter(ImageFilter.MedianFilter(3)).filter(ImageFilter.MinFilter(3))
    if name.startswith("rabbit"):  # no loose pieces of whiskers
        solid = solid.filter(ImageFilter.MinFilter(5)).filter(ImageFilter.MaxFilter(5))
    solid = Image.fromarray((largest(np.asarray(solid) > 0) * 255).astype(np.uint8))
    alpha = solid.filter(ImageFilter.GaussianBlur(0.7))
    inside = np.asarray(solid.filter(ImageFilter.MinFilter(3))) > 0
    known = Image.fromarray(np.dstack([part, inside * 255.0]).astype(np.uint8), "RGBA")
    near = np.asarray(known.convert("RGBa").filter(ImageFilter.GaussianBlur(2)).convert("RGBA"))[..., :3]
    color = np.where(inside[..., None], part, near)
    image = Image.merge("RGBA", (*Image.fromarray(np.clip(color, 0, 255).astype(np.uint8)).split(), alpha))
    return image.crop(solid.getbbox())


def feet(image, count):
    """The middle of each foot as a share of the width: the lowest places of the outline."""
    alpha = np.asarray(image.split()[3]) > 128
    height, width = alpha.shape
    low = np.where(alpha.any(0), height - np.argmax(alpha[::-1], 0), 0).astype(np.float32)
    found = []
    for step in range(count):
        # Two in front, two behind
        half = np.zeros(width, bool)
        half[:int(width * 0.58)] = True
        x = int(np.argmax(np.where(half if step < 2 else ~half, low, 0)))
        near = [i for i in range(max(0, x - width // 12), min(width, x + width // 12)) if low[i] > low[x] - height * 0.03]
        middle = sum(near) / len(near)
        found.append(round(middle / width, 3))
        low[max(0, int(middle - width * 0.075)):int(middle + width * 0.075)] = 0
    return sorted(found)


def main():
    anchors = json.loads((PARTS / "anchors.json").read_text(encoding="utf-8"))
    legs = {}
    for sheet_name, (size, pictures) in SHEETS.items():
        sheet = Image.open(HERE / "source" / f"{sheet_name.strip()}.png")
        for name, box in pictures.items():
            image = cut(sheet, box, name)
            image = image.convert("RGBa").resize((round(image.width * size), round(image.height * size)), Image.Resampling.LANCZOS).convert("RGBA")
            image.save(PARTS / f"{name}.png", optimize=True)
            units = (image.width / 2, image.height / 2)
            if name in STANDS:
                anchors[name] = [round(units[0] / 2, 2), round(units[1] * (1 - STANDS[name]), 2)]
            elif not name.startswith("icon_"):
                legs[name] = [0.37, 0.57] if name.startswith("chicken") else FRONT_LEGS.get(name, feet(image, 4)[:2]) + feet(image, 4)[2:]
                anchors[name] = [round(units[0] / 2, 2), round(units[1] * 0.92, 2)]
            print(name, image.size, legs.get(name, ""))
    for name in ("cow_holstein", "cow_jersey", "sheep_merino", "sheep_suffolk"):
        legs[name] = feet(Image.open(PARTS / f"{name}.png"), 4)
        print(name, legs[name])
    legs = {name: {"legs": places, "hip": HIPS[name.split("_")[0]]} for name, places in legs.items()}
    (PARTS / "anchors.json").write_text(json.dumps(anchors, indent=2) + "\n", encoding="utf-8", newline="\n")
    (PARTS / "legs.json").write_text(json.dumps(legs, indent=2) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
