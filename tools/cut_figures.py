"""Cuts the owner's character sheets in tools/source into jointed parts.

Needs Python 3, Pillow and NumPy. Run from anywhere:
    python tools/cut_figures.py
Nothing is drawn here: the plain background is only made transparent. The
results go to tools/parts/figures.
"""
from collections import deque
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

SOURCE = Path(__file__).resolve().parent / "source"
OUT = Path(__file__).resolve().parent / "parts/figures"

# The box around each part on its sheet: x0, y0, x1, y1
FARMER = {"head": (90, 60, 435, 378), "body": (495, 60, 735, 397), "arm_rear": (70, 458, 200, 640), "hand_rear": (262, 460, 400, 728),
          "arm_front": (465, 458, 600, 640), "hand_front": (660, 460, 785, 728), "thigh_rear": (70, 817, 220, 1005),
          "shin_rear": (250, 840, 392, 1002), "foot_rear": (250, 985, 392, 1074), "thigh_front": (462, 817, 600, 1005), "shin_front": (640, 840, 800, 1002), "foot_front": (640, 985, 800, 1074)}
HEN = {"head": (55, 140, 250, 418), "body": (270, 70, 615, 460), "wing": (632, 210, 805, 402), "thigh_rear": (178, 532, 365, 778),
       "shin_rear": (155, 840, 325, 1000), "foot_rear": (155, 984, 325, 1066), "thigh_front": (497, 532, 685, 778)}
WOMAN = {"head": (105, 80, 415, 385), "body": (460, 40, 740, 478), "arm_rear": (85, 550, 190, 655), "hand_rear": (265, 530, 395, 782),
         "arm_front": (480, 550, 585, 655), "hand_front": (665, 530, 795, 782), "thigh_rear": (80, 845, 190, 1065),
         "shin_rear": (280, 850, 380, 1010), "foot_rear": (280, 1000, 380, 1092), "thigh_front": (478, 845, 585, 1065), "shin_front": (685, 850, 785, 1010), "foot_front": (685, 1000, 785, 1092)}
ROOSTER = {"head": (70, 140, 224, 356), "body": (224, 112, 501, 360), "wing": (499, 212, 632, 350), "thigh_rear": (165, 396, 282, 534),
           "shin_rear": (150, 572, 255, 666), "foot_rear": (150, 656, 255, 698), "thigh_front": (394, 396, 510, 534)}
CHICK = {"head": (748, 182, 886, 345), "body": (912, 168, 1115, 356), "wing": (1150, 215, 1268, 332), "thigh_rear": (838, 400, 953, 534),
         "shin_rear": (825, 575, 928, 668), "foot_rear": (825, 658, 928, 698), "thigh_front": (1066, 400, 1180, 534)}
OPEN = ("farmer_woman_front", "farmer_woman_back", "rooster", "woman_turned_front", "woman_turned_back", "rooster_back")  # paper shows between hair or feathers
# Bodies end above the painted legs, because the legs are parts of their own.
WOMAN_ARMS = {"arm_rear": (74, 304, 130, 352), "hand_rear": (170, 304, 234, 408), "arm_front": (276, 304, 332, 352), "hand_front": (380, 300, 438, 407)}
TURNED = {"woman_turned_front": {"head": (32, 84, 196, 248), "body": (206, 84, 324, 274), **WOMAN_ARMS},
          "woman_turned_back": {"head": (350, 84, 498, 248), "body": (522, 84, 632, 275)},
          "hen_brown_turned": {"head": (1024, 90, 1142, 248)},
          "rooster_back": {"head": (54, 512, 160, 655), "body": (174, 516, 342, 664)},
          "chick_back": {"body": (836, 520, 980, 666)}}
FILES = {"rooster": "rooster_chick", "chick": "rooster_chick", **{name: "turned_parts" for name in TURNED}}  # several on one sheet
SHEETS = {**TURNED, "farmer_man_straight_front": FARMER, "farmer_man_straight_back": FARMER,
          "hen_white_straight_front": {"head": HEN["head"]}, "hen_white_straight_back": {"head": HEN["head"]},
          "farmer_woman_front": WOMAN, "farmer_woman_back": WOMAN, "hen_brown_front": HEN, "hen_brown_back": HEN, "rooster": ROOSTER, "chick": CHICK,
          "farmer_man_front": FARMER, "farmer_man_back": FARMER, "hen_white_front": HEN, "hen_white_back": HEN,
          "basket": {"": (150, 130, 880, 880)}, "watering_can": {"": (80, 150, 920, 870)}}


def flood(free):
    """The free places that can be reached from the border."""
    seen = np.zeros_like(free)
    h, w = free.shape
    todo = deque([(y, x) for y in range(h) for x in (0, w - 1)] + [(y, x) for y in (0, h - 1) for x in range(w)])
    while todo:
        y, x = todo.popleft()
        if 0 <= y < h and 0 <= x < w and free[y, x] and not seen[y, x]:
            seen[y, x] = True
            todo.extend(((y + 1, x), (y - 1, x), (y, x + 1), (y, x - 1)))
    return seen


def cut(sheet, box, open_handles, limit=7):
    """[limit] is how far a colour may be from the paper and still count as paper."""
    part = np.asarray(sheet.crop(box).convert("RGB")).astype(np.float32)
    border = np.concatenate([part[0], part[-1], part[:, 0], part[:, -1]])
    paper = np.median(border, 0)
    # Blue tells the cream feathers from the cream paper best.
    away = np.maximum(np.abs(part - paper).max(2), (paper[2] - part[..., 2]))
    away = np.asarray(Image.fromarray(np.clip(away * 4, 0, 255).astype(np.uint8)).filter(ImageFilter.MedianFilter(3))).astype(np.float32) / 4
    outside = flood(away < limit)
    if open_handles:
        outside |= away < limit * .7
    solid = Image.fromarray((~outside * 255).astype(np.uint8))
    solid = solid.filter(ImageFilter.MedianFilter(5)).filter(ImageFilter.MinFilter(3))
    alpha = solid.filter(ImageFilter.GaussianBlur(.8))
    # Edge colours come from just inside, so no light rim of paper stays.
    inside = np.asarray(solid.filter(ImageFilter.MinFilter(3))) > 0
    known = Image.fromarray(np.dstack([part, inside * 255.]).astype(np.uint8), "RGBA")
    near = np.asarray(known.convert("RGBa").filter(ImageFilter.GaussianBlur(3)).convert("RGBA"))[..., :3]
    color = np.where(inside[..., None], part, near)
    return Image.merge("RGBA", (*Image.fromarray(np.clip(color, 0, 255).astype(np.uint8)).split(), alpha))


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, parts in SHEETS.items():
        sheet = Image.open(SOURCE / f"{FILES.get(name, name)}.png")
        for part, box in parts.items():
            fine = 3 if name in TURNED else 1  # small drawings are cut enlarged, so thin gaps stay open
            large = sheet.crop(box).convert("RGB")
            large = large.resize((large.width * fine, large.height * fine), Image.Resampling.BICUBIC)
            image = cut(large, (0, 0, *large.size), open_handles=not part or name in OPEN, limit=20 if name in TURNED else 14 if name == "rooster" else 7)
            if fine > 1:
                image = image.convert("RGBa").resize((box[2] - box[0], box[3] - box[1]), Image.Resampling.BOX).convert("RGBA")
            image.save(OUT / f"{name}{'_' if part else ''}{part}.png", optimize=True)


if __name__ == "__main__":
    main()
