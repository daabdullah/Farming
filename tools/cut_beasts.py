"""Cuts the sheets of animals in separate parts (tools/source/<name>_front.png and _back.png) into tools/parts/beasts.

The two pieces of each leg become one long picture, because the game bends the legs itself, at the real joints.
Needs Python 3, Pillow and NumPy. Nothing is drawn here: the paper becomes transparent and open ends fade out.
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from cut_sheets import largest, spread

SOURCE = Path(__file__).resolve().parent / "source"
OUT = Path(__file__).resolve().parent / "parts/beasts"
FINE = 3  # works on enlarged pictures, so the thin outlines hold the paper back


def cut(sheet, box, keep=(), fade=()):
    """
    [keep] are areas that belong to the animal although they have the colour of the paper.
    [fade] are lines x0, y0, x1, y1: the picture is gone at the first point and full at the second. All in pixels of the sheet.
    """
    x0, y0 = box[:2]
    large = sheet.crop(box).convert("RGB")
    size = large.size
    large = large.resize((size[0] * FINE, size[1] * FINE), Image.Resampling.BICUBIC)
    part = np.asarray(large).astype(np.float32)
    paper = np.median(np.concatenate([part[0], part[-1], part[:, 0], part[:, -1]]), 0)
    away = np.asarray(large.filter(ImageFilter.GaussianBlur(1.2))).astype(np.float32)
    free = np.abs(away - paper).max(2) < 9
    if keep:
        mask = Image.new("L", large.size)
        for area in keep:
            ImageDraw.Draw(mask).polygon([((x - x0) * FINE, (y - y0) * FINE) for x, y in area], fill=255)
        free &= np.asarray(mask) == 0
    border = np.zeros_like(free)
    border[0] = border[-1] = border[:, 0] = border[:, -1] = True
    solid = Image.fromarray((~spread(border, free) * 255).astype(np.uint8)).filter(ImageFilter.MinFilter(5))
    solid = Image.fromarray((largest(np.asarray(solid) > 0) * 255).astype(np.uint8))
    inside = np.asarray(solid.filter(ImageFilter.MinFilter(5))) > 0
    known = Image.fromarray(np.dstack([part, inside * 255.0]).astype(np.uint8), "RGBA")
    near = np.asarray(known.convert("RGBa").filter(ImageFilter.GaussianBlur(5)).convert("RGBA"))[..., :3]
    color = np.where(inside[..., None], part, near)
    alpha = np.asarray(solid.filter(ImageFilter.GaussianBlur(1.5))).astype(np.float32)
    ys, xs = np.mgrid[0:part.shape[0], 0:part.shape[1]] / FINE
    for ax, ay, bx, by in fade:
        wayx, wayy = bx - ax, by - ay
        t = np.clip(((xs + x0 - ax) * wayx + (ys + y0 - ay) * wayy) / (wayx ** 2 + wayy ** 2), 0, 1)
        alpha = alpha * t * t * (3 - 2 * t)
    image = Image.fromarray(np.dstack([color, alpha]).astype(np.uint8), "RGBA")
    return image.convert("RGBa").resize(size, Image.Resampling.BOX).convert("RGBA")


def without_neck(body, at):
    """The pink end of the neck is taken away, because the neck is a part of its own. [at] is a place in it."""
    pixels = np.asarray(body).copy()
    same = (np.abs(pixels[..., :3].astype(int) - pixels[at[1], at[0], :3]).max(2) < 26) & (np.arange(body.width) < at[0] * 2 + 8)
    seed = np.zeros_like(same)
    seed[at[1], at[0]] = True
    gone = Image.fromarray(spread(seed, same)).convert("L").filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(1))
    pixels[..., 3] = np.minimum(pixels[..., 3], 255 - np.asarray(gone))
    return Image.fromarray(pixels)


def leg(upper, lower, at, size):
    """One leg of two pieces. [at] is where the corner of the lower piece goes, [size] how it is stretched."""
    low = lower.convert("RGBa").resize((round(lower.width * size[0]), round(lower.height * size[1])), Image.Resampling.LANCZOS).convert("RGBA")
    page = Image.new("RGBA", (max(upper.width, at[0] + low.width), at[1] + low.height))
    page.alpha_composite(upper)
    page.alpha_composite(low, at)
    return page


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    front, back = (Image.open(SOURCE / f"cow_holstein_{side}.png") for side in ("front", "back"))
    parts = {
        "front_body": without_neck(cut(front, (190, 48, 500, 264), fade=[(212, 66, 232, 92)]), (30, 70)),
        "front_head": cut(front, (600, 44, 800, 264), keep=[[(770, 118), (790, 124), (791, 160), (770, 160)]], fade=[(794, 170, 772, 163)]),
        "front_tail": cut(front, (980, 62, 1072, 264), keep=[[(988, 74), (996, 74), (996, 90), (988, 90)]]),
        "back_body": without_neck(cut(back, (190, 46, 480, 260), fade=[(205, 66, 226, 92)]), (22, 72)),
        "back_head": cut(back, (598, 44, 800, 264), keep=[[(752, 111), (790, 114), (762, 150), (750, 150)]], fade=[(782, 160, 755, 148), (778, 112, 748, 124)]),
        "back_tail": cut(back, (1000, 58, 1108, 268)),
        "back_rump": cut(back, (766, 318, 886, 494), keep=[[(790, 340), (830, 328), (870, 350), (850, 440), (790, 440), (775, 380)]],
                         fade=[(768, 400, 788, 400), (820, 470, 820, 435)]),
    }
    fore = cut(back, (160, 325, 256, 494), keep=[[(185, 340), (225, 340), (243, 390), (236, 415), (225, 470), (196, 470), (186, 440), (180, 400)]],
               fade=[(200, 352, 200, 410), (166, 425, 186, 425), (249, 400, 236, 400)])
    hind = cut(front, (766, 326, 866, 498), keep=[[(790, 345), (840, 345), (850, 420), (846, 480), (822, 480), (795, 445), (780, 400)]],
               fade=[(815, 385, 815, 432), (772, 440, 796, 440), (860, 392, 846, 420)])
    knee = cut(front, (498, 560, 554, 688), keep=[[(516, 572), (546, 572), (540, 600), (518, 600)]], fade=[(525, 570, 525, 592)])
    hock = cut(front, (794, 556, 852, 688), keep=[[(806, 570), (836, 570), (842, 590), (822, 600)]], fade=[(820, 562, 820, 580)])
    parts["leg_fore"] = leg(fore, knee, (16, 130), (1.08, 1.3))
    parts["leg_hind"] = leg(hind, hock, (45, 141), (0.88, 1.07))
    for name, image in parts.items():
        image.save(OUT / f"cow_holstein_{name}.png", optimize=True)


if __name__ == "__main__":
    main()
