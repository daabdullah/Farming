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
          "shin_rear": (250, 840, 392, 1074), "thigh_front": (462, 817, 600, 1005), "shin_front": (640, 840, 800, 1074)}
HEN = {"head": (55, 140, 250, 418), "body": (270, 70, 615, 460), "wing": (632, 210, 805, 402), "thigh_rear": (178, 532, 365, 778),
       "shin_rear": (155, 840, 325, 1066), "thigh_front": (497, 532, 685, 778), "shin_front": (515, 840, 705, 1066)}
SHEETS = {"farmer_man_front": FARMER, "farmer_man_back": FARMER, "hen_white_front": HEN, "hen_white_back": HEN,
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


def cut(sheet, box, open_handles):
    part = np.asarray(sheet.crop(box).convert("RGB")).astype(np.float32)
    border = np.concatenate([part[0], part[-1], part[:, 0], part[:, -1]])
    paper = np.median(border, 0)
    # Blue tells the cream feathers from the cream paper best.
    away = np.maximum(np.abs(part - paper).max(2), (paper[2] - part[..., 2]))
    away = np.asarray(Image.fromarray(np.clip(away * 4, 0, 255).astype(np.uint8)).filter(ImageFilter.MedianFilter(3))).astype(np.float32) / 4
    outside = flood(away < 7)
    if open_handles:
        outside |= away < 5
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
        sheet = Image.open(SOURCE / f"{name}.png")
        for part, box in parts.items():
            image = cut(sheet, box, open_handles=not part)
            image.save(OUT / f"{name}{'_' if part else ''}{part}.png", optimize=True)


if __name__ == "__main__":
    main()
