"""Generates the launcher icons and in-app emblems from the pictures in logos/.

  drawable-nodpi/brina_logo_<name>.webp             the 108dp layer of an adaptive icon
  mipmap-xxxhdpi/brina_icon_<name>.webp             the icon before Android 8
  mipmap-*/ic_launcher.png, ic_launcher_round.png   the default icon before Android 8
  drawable-*/ic_launcher_dr.webp                    contacts, account and call notifications
  drawable-*/notification.webp                      the status bar silhouette
  drawable-nodpi/brina_emblem.webp                  the default logo inside the app
  drawable/brina_logo_<shape>.xml, brina_mark_mono  the marks alone, for themed icons, the splash and headers

Usage: python Tools/branding/generate_logos.py   (needs numpy, opencv-python and pillow)
"""
import pathlib
import re

import cv2
import numpy as np
from PIL import Image

HERE = pathlib.Path(__file__).resolve().parent
RES = HERE.parent.parent / 'TMessagesProj/src/main/res'
DENSITIES = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}
SHAPES = ('cat_glam', 'kiss', 'ribbon_b')
TONES = ('espresso', 'powder_blue')
DEFAULT = 'cat_glam_espresso'
# The pictures show the middle 1024 of a 1536 canvas at twice the size, as launchers show the middle 72 of 108dp.
CANVAS, SEEN, SCALE = 1536, 1024, 2
FULL, OFF = CANVAS * SCALE, (CANVAS - SEEN) // 2 * SCALE


def contours(svg, index=0):
    data = re.findall(r'<path[^>]*\sd="([^"]+)"', (HERE / 'logos/svg' / svg).read_text())[index]
    out = []
    for command, numbers in re.findall(r'([MLCZ])([^MLCZ]*)', data):
        v = np.array([float(n) for n in re.findall(r'-?\d+(?:\.\d+)?', numbers)]).reshape(-1, 2)
        if command == 'M':
            out.append([v[0]])
        elif command == 'L':
            out[-1].extend(v)
        elif command == 'C':
            for a, b, c in v.reshape(-1, 3, 2):
                s = out[-1][-1]
                t = np.linspace(0, 1, 33)[1:, None]
                out[-1].extend((1 - t) ** 3 * s + 3 * (1 - t) ** 2 * t * a + 3 * (1 - t) * t * t * b + t ** 3 * c)
    return [np.array(c) for c in out]


def filled(shape, size, scale, shift=0.0):
    mask = np.zeros((size, size), np.uint8)
    cv2.fillPoly(mask, [np.round((c - shift) * scale * 16).astype(np.int32) for c in shape], 255, cv2.LINE_AA, 4)
    return mask.astype(np.float32) / 255


def plane(picture, where):
    """The colour of a region as a smooth function of the position, to carry on beyond the picture."""
    y, x = np.nonzero(where)
    pick = np.random.default_rng(1).choice(len(y), min(len(y), 60000), replace=False)
    y, x = (y[pick] + OFF) / FULL - 0.5, (x[pick] + OFF) / FULL - 0.5
    basis = np.c_[np.ones(len(x)), x, y]
    k = np.linalg.lstsq(basis, picture[where][pick], rcond=None)[0]
    gy, gx = np.mgrid[0:FULL, 0:FULL].astype(np.float32) / FULL - 0.5
    return np.clip(k[0] + gx[..., None] * k[1] + gy[..., None] * k[2], 0, 255).astype(np.float32)


def layer(shape, tone):
    picture = np.asarray(Image.open(HERE / f'logos/brinagram_peeking_{shape}_{tone}.webp').convert('RGBA')).astype(np.float32)
    mark = filled(contours(f'peeking_{shape}_mark.svg'), FULL, SCALE)
    seen = mark[OFF:FULL - OFF, OFF:FULL - OFF]
    solid = picture[..., 3] > 254
    deep = cv2.erode(solid.astype(np.uint8), np.ones((61, 61))) > 0
    core = cv2.erode((seen > 0.99).astype(np.uint8), np.ones((81, 81))) > 0
    clear = cv2.dilate((seen > 0.01).astype(np.uint8), np.ones((161, 161))) == 0
    ink, ground = plane(picture[..., :3], core & deep), plane(picture[..., :3], clear & deep)
    shade = cv2.GaussianBlur(np.pad(mark, ((8, 0), (8, 0)), 'edge')[:FULL, :FULL], (0, 0), 14)[..., None]
    beyond = ground * (1 - 0.45 * shade)
    beyond = beyond + (ink - beyond) * mark[..., None]
    keep = np.zeros((FULL, FULL), np.float32)
    keep[OFF:FULL - OFF, OFF:FULL - OFF] = cv2.erode(np.pad(solid.astype(np.uint8), 1), np.ones((49, 49)))[1:-1, 1:-1]
    keep = cv2.GaussianBlur(keep, (0, 0), 7)[..., None]
    inside = np.zeros((FULL, FULL, 3), np.float32)
    inside[OFF:FULL - OFF, OFF:FULL - OFF] = picture[..., :3]
    return Image.fromarray(np.clip(beyond + (inside - beyond) * keep, 0, 255).astype(np.uint8))


def emblem(name, size, margin=0):
    """Premultiplied while it is scaled, so that the corners do not pick up a fringe."""
    picture = Image.open(HERE / f'logos/brinagram_peeking_{name}.webp').convert('RGBa')
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    out.paste(picture.resize((size - margin * 2,) * 2, Image.LANCZOS).convert('RGBA'), (margin, margin))
    return out


def silhouette(size):
    big = 1024
    whole = filled(contours('peeking_cat_glam_mark.svg'), big, 1, 256)
    frame = filled(contours('peeking_cat_glam_espresso.svg'), big, 1, 256)
    alpha = Image.fromarray((np.minimum(whole, frame) * 255).astype(np.uint8)).resize((size, size), Image.LANCZOS)
    out = Image.new('RGBA', (size, size), (255, 255, 255, 0))
    out.putalpha(alpha)
    return out


VECTOR = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="{size}"
    android:viewportHeight="{size}">
{body}
</vector>
'''
PATH = '''    <path
        android:fillColor="#FFFFFFFF"
        android:fillType="evenOdd"
        android:pathData="{}" />'''


def outline(svg):
    return re.search(r'<path[^>]*\sd="([^"]+)"', (HERE / 'logos/svg' / svg).read_text()).group(1)


def write_vectors():
    def save(name, size, body):
        (RES / f'drawable/{name}.xml').write_text(VECTOR.format(size=size, body=body), newline='\n')

    for shape in SHAPES:
        save(f'brina_logo_{shape}', CANVAS, PATH.format(outline(f'peeking_{shape}_mark.svg')))
    save('brina_logo_cat_glam_accent', CANVAS, PATH.format(outline('peeking_cat_glam_accent.svg')))
    corner = (CANVAS - SEEN) // 2
    save('brina_mark_mono', SEEN, f'''    <group android:translateX="-{corner}" android:translateY="-{corner}">
    <clip-path android:pathData="{outline('peeking_cat_glam_espresso.svg')}" />
{PATH.format(outline('peeking_cat_glam_mark.svg'))}
    </group>''')


if __name__ == '__main__':
    write_vectors()
    for shape in SHAPES:
        for tone in TONES:
            name = f'{shape}_{tone}'
            layer(shape, tone).resize((648, 648), Image.LANCZOS).save(RES / f'drawable-nodpi/brina_logo_{name}.webp', quality=95, method=6)
            if name != DEFAULT:
                emblem(name, 192, 6).save(RES / f'mipmap-xxxhdpi/brina_icon_{name}.webp', quality=95, method=6)
    emblem(DEFAULT, 640).save(RES / 'drawable-nodpi/brina_emblem.webp', quality=95, method=6)
    for density, s in DENSITIES.items():
        icon = emblem(DEFAULT, round(48 * s), round(s * 1.5))
        icon.save(RES / f'mipmap-{density}/ic_launcher.png', optimize=True)
        icon.save(RES / f'mipmap-{density}/ic_launcher_round.png', optimize=True)
        dr = RES / f'drawable-{density}/ic_launcher_dr.webp'
        emblem(DEFAULT, Image.open(dr).width, round(s)).save(dr, quality=95, method=6)
        bar = RES / f'drawable-{density}/notification.webp'
        if bar.exists():
            silhouette(Image.open(bar).width).save(bar, lossless=True)
