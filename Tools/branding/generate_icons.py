"""Generates the Brinagram launcher icon and medallion from brinagram_icon_source.png.

  drawable-nodpi/brina_icon_scene.png               adaptive icon background: the whole picture (108dp layer)
  drawable-nodpi/brina_medallion.png                the medallion alone, cut out
  mipmap-*/ic_launcher.png, ic_launcher_round.png   legacy icons (before Android 8)
  drawable-*/ic_launcher_dr.webp                    contacts, account and call notifications

Usage: python Tools/branding/generate_icons.py   (needs numpy and pillow)
"""
import pathlib

import numpy as np
from PIL import Image, ImageFilter

HERE = pathlib.Path(__file__).resolve().parent
RES = HERE.parent.parent / 'TMessagesProj/src/main/res'
DENSITIES = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}

src = Image.open(HERE / 'brinagram_icon_source.png').convert('RGB')
W = src.width
# the red disc, and the circle through the outer edge of the icing that stands a little proud of it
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
    # premultiplied, so the edge does not pick up the background
    return medallion.convert('RGBa').resize((size, size), Image.LANCZOS).convert('RGBA')


def padded(canvas, size):
    out = Image.new('RGBA', (canvas, canvas), (0, 0, 0, 0))
    m = scaled(size)
    out.paste(m, ((canvas - size) // 2,) * 2)
    return out


scaled(640).save(RES / 'drawable-nodpi/brina_medallion.png', optimize=True)

# Launchers show the middle 72 of 108dp: the medallion fills 80% of that, the picture's own surroundings the rest.
# Past the picture's edges, which only show while an icon is dragged, it is mirrored and softened.
LAYER = 432
visible = side / 0.80
span = visible * 108 / 72
pad = int(np.ceil((span - W) / 2 + max(abs(mx - W / 2), abs(my - W / 2)))) + 2
big = np.pad(np.asarray(src), ((pad, pad), (pad, pad), (0, 0)), mode='reflect')
big = Image.fromarray(big)
soft = big.filter(ImageFilter.GaussianBlur(24))
keep = Image.new('L', big.size, 0)
keep.paste(255, (pad + 20, pad + 20, pad + W - 20, pad + W - 20))
big = Image.composite(big, soft, keep.filter(ImageFilter.GaussianBlur(10)))
x0, y0 = mx + pad - span / 2, my + pad - span / 2
big.resize((LAYER, LAYER), Image.LANCZOS, box=(x0, y0, x0 + span, y0 + span)).save(RES / 'drawable-nodpi/brina_icon_scene.png', optimize=True)

for name, s in DENSITIES.items():
    size = round(48 * s)
    icon = padded(size, round(46 * s))
    icon.save(RES / f'mipmap-{name}/ic_launcher.png', optimize=True)
    icon.save(RES / f'mipmap-{name}/ic_launcher_round.png', optimize=True)
    dr = RES / f'drawable-{name}/ic_launcher_dr.webp'
    size = Image.open(dr).width
    padded(size, size - round(2 * s)).save(dr, quality=92)
print('icing', round(ix), round(iy), round(ir), 'medallion', box, 'span', round(span), 'pad', pad)
