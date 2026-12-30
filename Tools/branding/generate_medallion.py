"""Cuts the medallion of the send button, drawable-nodpi/brina_medallion.png, out of brinagram_icon_source.png.

Usage: python Tools/branding/generate_icons.py   (needs numpy and pillow)
"""
import pathlib

import numpy as np
from PIL import Image

HERE = pathlib.Path(__file__).resolve().parent
RES = HERE.parent.parent / 'TMessagesProj/src/main/res'

src = Image.open(HERE / 'brinagram_icon_source.png').convert('RGB')
W = src.width
DISC = (620, 627, 428)
ICING = [(233, 448), (337, 290), (460, 214), (620, 175), (779, 191), (900, 264), (978, 383)]


def circle_through(points):
    p = np.array(points, float)
    a = np.c_[2 * p, np.ones(len(p))]
    x, y, c = np.linalg.lstsq(a, (p ** 2).sum(1), rcond=None)[0]
    return x, y, np.sqrt(c + x * x + y * y)


yy, xx = np.mgrid[0:W, 0:W] + 0.5


def cover(cx, cy, r):
    return np.clip(r - np.hypot(xx - cx, yy - cy) + 0.5, 0, 1)


ix, iy, ir = circle_through(ICING)
above = (yy < 458 - (xx - 233) * (458 - 374) / (979 - 233)).astype(float)
alpha = np.maximum(cover(*DISC), cover(ix, iy, ir) * above)
cut = Image.fromarray(np.dstack([np.asarray(src), (alpha * 255).astype('uint8')]), 'RGBA')
box = cut.getchannel('A').getbbox()
side = max(box[2] - box[0], box[3] - box[1])
mx, my = (box[0] + box[2]) / 2, (box[1] + box[3]) / 2
left, top = round(mx - side / 2), round(my - side / 2)
medallion = cut.crop((left, top, left + side, top + side))


def scaled(size):
    # Premultiplied, so that edges do not pick up the background.
    return medallion.convert('RGBa').resize((size, size), Image.LANCZOS).convert('RGBA')


scaled(640).save(RES / 'drawable-nodpi/brina_medallion.png', optimize=True)
