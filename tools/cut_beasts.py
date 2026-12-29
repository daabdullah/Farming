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


def cut(sheet, box, keep=(), fade=(), blue=False, away_from=(), soft=()):
    """
    [keep] are areas that belong to the animal although they have the colour of the paper.
    [fade] are lines x0, y0, x1, y1: the picture is gone at the first point and full at the second. All in pixels of the sheet.
    [away_from] are areas that are taken out, and [soft] are areas in which the border fades out over about 12 pixels.
    On [blue] paper everything that is clearly blue goes away, also shadows.
    """
    x0, y0 = box[:2]
    large = sheet.crop(box).convert("RGB")
    size = large.size

    def areas(shapes, blur):
        mask = Image.new("L", (size[0] * FINE, size[1] * FINE))
        for shape in shapes:
            ImageDraw.Draw(mask).polygon([((x - x0) * FINE, (y - y0) * FINE) for x, y in shape], fill=255)
        return np.asarray(mask.filter(ImageFilter.GaussianBlur(blur))).astype(np.float32) / 255

    large = large.resize((size[0] * FINE, size[1] * FINE), Image.Resampling.BICUBIC)
    part = np.asarray(large).astype(np.float32)
    paper = np.median(np.concatenate([part[0], part[-1], part[:, 0], part[:, -1]]), 0)
    away = np.asarray(large.filter(ImageFilter.GaussianBlur(1.2))).astype(np.float32)
    free = np.abs(away - paper).max(2) < 9
    if blue:
        free = away[..., 2] - away[..., 0] > 38
    if away_from:
        free |= areas(away_from, 0) > 0.5
    if keep:
        free &= areas(keep, 0) < 0.5
    border = np.zeros_like(free)
    border[0] = border[-1] = border[:, 0] = border[:, -1] = True
    solid = Image.fromarray((~(free if blue else spread(border, free)) * 255).astype(np.uint8)).filter(ImageFilter.MinFilter(5))
    solid = Image.fromarray((largest(np.asarray(solid) > 0) * 255).astype(np.uint8))
    inside = np.asarray(solid.filter(ImageFilter.MinFilter(5))) > 0
    known = Image.fromarray(np.dstack([part, inside * 255.0]).astype(np.uint8), "RGBA")
    near = np.asarray(known.convert("RGBa").filter(ImageFilter.GaussianBlur(5)).convert("RGBA"))[..., :3]
    color = np.where(inside[..., None], part, near)
    alpha = np.asarray(solid.filter(ImageFilter.GaussianBlur(1.5))).astype(np.float32)
    if soft:
        within = np.asarray(solid.filter(ImageFilter.GaussianBlur(7 * FINE))).astype(np.float32) / 255
        t = np.clip((within - 0.52) / 0.42, 0, 1)
        alpha = alpha * (1 - areas(soft, 4 * FINE) * (1 - t * t * (3 - 2 * t)))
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


# Sheets with 7 parts on blue paper. For each part: the box on the sheet, areas to take out, areas with a soft border.
# Taken out are the cut end of the neck, stumps of the legs (the legs are parts of their own) and second legs.
COWS = {
    "cow_highland": {
        "body": ((75, 95, 405, 345), [[(60, 90), (118, 120), (129, 135), (130, 155), (126, 185), (115, 208), (98, 217), (60, 225)],
                 [(100, 309), (181, 309), (186, 319), (240, 319), (240, 345), (100, 345)], [(278, 296), (287, 296), (289, 309), (326, 309), (326, 345), (278, 345)],
                 [(376, 205), (386, 205), (405, 240), (405, 345), (385, 345), (371, 262)], [(326, 298), (380, 298), (380, 345), (326, 345)]], [[(80, 100), (150, 100), (155, 165), (125, 222), (80, 222)]]),
        "front_head": ((412, 70, 690, 335), [[(500, 300), (690, 300), (690, 335), (500, 335)]], [[(520, 268), (660, 268), (660, 340), (520, 340)], [(632, 158), (670, 158), (670, 340), (545, 340), (560, 310), (605, 285), (635, 240)]]),
        "back_head": ((720, 70, 962, 328), [], [[(920, 160), (965, 160), (965, 330), (865, 330), (885, 295), (930, 235)]]),
        "tail": ((345, 425, 458, 655), [], []),
        "leg_fore": ((622, 418, 728, 658), [], [[(610, 400), (740, 400), (740, 505), (662, 505), (662, 545), (610, 545)]]),
        "leg_hind": ((888, 418, 1010, 658), [], [[(870, 400), (1020, 400), (1020, 505), (935, 515), (870, 515)]])},
    "cow_jersey": {
        "body": ((80, 275, 338, 450), [[(60, 265), (113, 286), (121, 297), (123, 315), (118, 335), (105, 351), (90, 355), (60, 360)]], [[(80, 275), (140, 275), (143, 320), (112, 356), (80, 356)]]),
        "front_head": ((368, 240, 532, 436), [[(430, 402), (532, 402), (532, 436), (430, 436)]], [[(452, 382), (532, 382), (532, 438), (452, 438)], [(508, 300), (535, 300), (535, 438), (470, 438), (480, 415), (505, 380)]]),
        "back_head": ((565, 240, 725, 436), [[(712, 314), (695, 330), (682, 352), (674, 380), (669, 405), (670, 440), (730, 440), (730, 310)]],
                      [[(680, 310), (725, 310), (725, 440), (655, 440), (662, 400), (668, 350)]]),
        "tail": ((918, 272, 992, 458), [], []),
        "leg_fore": ((1012, 285, 1138, 538), [[(1000, 280), (1140, 280), (1140, 338), (1062, 338), (1066, 400), (1087, 420), (1087, 470), (1078, 538), (1000, 538)], [(1115, 370), (1140, 370), (1140, 440), (1119, 425)]],
                     [[(1050, 280), (1140, 280), (1140, 415), (1088, 415), (1086, 432), (1050, 432)]]),
        "leg_hind": ((1168, 290, 1275, 526), [[(1160, 420), (1185, 416), (1205, 402), (1218, 404), (1224, 414), (1240, 441), (1245, 470), (1241, 495), (1235, 526), (1160, 526)]],
                     [[(1160, 280), (1280, 280), (1280, 398), (1224, 402), (1215, 410), (1160, 420)]])},
    "cow_brown_swiss": {
        "body": ((70, 98, 388, 342), [[(50, 105), (118, 122), (127, 140), (128, 165), (121, 192), (108, 215), (88, 229), (50, 229)],
                 [(170, 319), (230, 319), (230, 345), (170, 345)], [(340, 296), (388, 296), (388, 320), (340, 320)]], [[(75, 105), (148, 105), (150, 170), (115, 233), (75, 233)]]),
        "front_head": ((446, 90, 656, 328), [], [[(632, 150), (670, 150), (670, 340), (575, 340), (590, 300), (625, 260)]]),
        "back_head": ((748, 90, 952, 332), [], [[(912, 165), (960, 165), (960, 335), (880, 335), (890, 300), (925, 240)]]),
        "tail": ((362, 440, 442, 658), [], []),
        "leg_fore": ((624, 430, 718, 670), [], [[(610, 400), (740, 400), (740, 505), (667, 505), (667, 545), (610, 545)]]),
        "leg_hind": ((898, 436, 994, 670), [], [[(870, 400), (1020, 400), (1020, 515), (930, 520), (870, 520)]])},
    "cow_ayrshire": {
        "body": ((85, 95, 384, 330), [[(70, 100), (124, 123), (136, 135), (137, 155), (132, 180), (122, 200), (108, 211), (70, 214)],
                 [(182, 304), (230, 304), (230, 335), (182, 335)], [(340, 283), (384, 283), (384, 300), (340, 300)]], [[(90, 105), (156, 105), (158, 165), (120, 216), (90, 216)]]),
        "front_head": ((456, 84, 658, 312), [[(540, 288), (658, 288), (658, 312), (540, 312)]], [[(555, 262), (658, 262), (658, 318), (555, 318)], [(628, 152), (662, 152), (662, 318), (570, 318), (585, 290), (625, 240)]]),
        "back_head": ((760, 84, 948, 305), [], [[(910, 165), (960, 165), (960, 310), (865, 310), (880, 285), (920, 235)]]),
        "tail": ((346, 424, 450, 642), [], []),
        "leg_fore": ((626, 418, 720, 650), [], [[(610, 400), (740, 400), (740, 495), (664, 495), (664, 530), (610, 530)]]),
        "leg_hind": ((892, 415, 1005, 650), [], [[(870, 400), (1020, 400), (1020, 495), (925, 503), (870, 510)]])},
    "cow_red_chittagong": {
        "body": ((138, 76, 502, 326), [[(120, 85), (178, 99), (185, 120), (185, 145), (180, 170), (170, 190), (155, 206), (120, 210)]], [[(140, 85), (205, 85), (207, 150), (175, 212), (140, 212)]]),
        "front_head": ((602, 68, 822, 320), [[(690, 298), (822, 298), (822, 320), (690, 320)]], [[(700, 272), (822, 272), (822, 325), (700, 325)], [(785, 158), (820, 158), (820, 325), (735, 325), (745, 300), (782, 250)]]),
        "back_head": ((962, 68, 1186, 320), [[(1165, 166), (1145, 195), (1128, 230), (1118, 265), (1114, 325), (1200, 325), (1200, 165)]],
                      [[(1130, 165), (1200, 165), (1200, 325), (1085, 325), (1100, 280), (1115, 220)]]),
        "tail": ((504, 434, 584, 662), [], []),
        "leg_fore": ((776, 418, 872, 672), [], [[(760, 400), (880, 400), (880, 500), (815, 500), (815, 540), (760, 540)]]),
        "leg_hind": ((1052, 405, 1186, 672), [[(1050, 530), (1068, 527), (1085, 512), (1105, 511), (1118, 521), (1139, 552), (1150, 580), (1152, 610), (1148, 635), (1136, 672), (1050, 672)]],
                     [[(1040, 400), (1190, 400), (1190, 505), (1118, 508), (1100, 520), (1040, 535)]])},
}


def cows():
    for name, parts in COWS.items():
        sheet = Image.open(SOURCE / f"{name}_parts.png")
        for part, (box, gone, soft) in parts.items():
            cut(sheet, box, away_from=gone, soft=soft, blue=True).save(OUT / f"{name}_{part}.png", optimize=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    front, back = (Image.open(SOURCE / f"cow_holstein_{side}.png") for side in ("front", "back"))
    parts = {
        "front_body": without_neck(cut(front, (190, 48, 500, 264), fade=[(212, 66, 232, 92)]), (30, 70)),
        "front_head": cut(front, (600, 44, 800, 264), keep=[[(770, 118), (790, 124), (791, 160), (770, 160)]], fade=[(794, 170, 772, 163)]),
        "front_tail": cut(front, (980, 62, 1072, 264), keep=[[(988, 74), (996, 74), (996, 90), (988, 90)]]),
        "back_body": without_neck(cut(back, (190, 46, 480, 260), fade=[(205, 66, 226, 92)]), (22, 72)),
        "back_head": cut(back, (598, 44, 800, 264), keep=[[(752, 111), (790, 114), (762, 150), (750, 150)]], fade=[(782, 160, 755, 148), (766, 112, 740, 124)]),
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
    cows()
    parts["leg_fore"] = leg(fore, knee, (16, 130), (1.08, 1.3))
    parts["leg_hind"] = leg(hind, hock, (45, 141), (0.88, 1.07))
    for name, image in parts.items():
        image.save(OUT / f"cow_holstein_{name}.png", optimize=True)


if __name__ == "__main__":
    main()
