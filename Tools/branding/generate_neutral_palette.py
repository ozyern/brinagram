"""Moves the dark themes (assets/darkblue.attheme and assets/night.attheme) onto one neutral surface ramp.

Only dull navy and grey surfaces move; accents, avatars and charts keep their colours. Idempotent. Run from the
repository root.
"""
import colorsys
import re

ASSETS = "TMessagesProj/src/main/assets/"
RAMP = [(0, 0), (31, 0), (40, 26), (47, 30), (60, 38), (90, 58), (120, 82), (255, 255)]
SET = {
    "windowBackgroundGray": 0xFF000000, "windowBackgroundWhite": 0xFF1A1A1A, "chat_wallpaper": 0xFF000000,
    "actionBarDefault": 0xFF000000, "graySection": 0xFF000000, "divider": 0x33FFFFFF,
    "dialogBackground": 0xFF1E1E1E, "dialogBackgroundGray": 0xFF000000, "chats_menuBackground": 0xFF1A1A1A,
    "chat_messagePanelBackground": 0xFF1E1E1E, "chat_topPanelBackground": 0xFF1E1E1E,
    "chat_inBubble": 0xFF262626, "chat_inBubbleSelected": 0xFF333333, "switchTrack": 0xFF535353,
}
KEEP = re.compile(r"^(avatar_|statisticChart|color_|premium|text_Red|voipgroup|wallpaperFileOffset|gift_|wallet_)")


def ramp(level):
    for (a, ca), (b, cb) in zip(RAMP, RAMP[1:]):
        if level <= b:
            return round(ca + (cb - ca) * (level - a) / (b - a))


def neutral(color):
    r, g, b = (color >> s & 255 for s in (16, 8, 0))
    h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    if not (0.5 < h < 0.7 and 0.02 < s < 0.45 and l < 0.36):
        return color
    grey = ramp(l * 255)
    return color & 0xFF000000 | grey << 16 | grey << 8 | grey


for name in ("darkblue", "night"):
    path = ASSETS + name + ".attheme"
    with open(path, "rb") as f:
        head, mark, tail = f.read().partition(b"WPS")
    lines, seen = [], set()
    for line in head.decode("utf-8").splitlines():
        m = re.match(r"^(\w+)=(-?\d+)\s*$", line)
        if m:
            key, old = m[1], int(m[2]) & 0xFFFFFFFF
            new = SET.get(key, old if KEEP.match(key) else neutral(old))
            seen.add(key)
            line = "%s=%d" % (key, new - (1 << 32) if new >> 31 else new)
        lines.append(line)
    lines += ["%s=%d" % (k, v - (1 << 32) if v >> 31 else v) for k, v in SET.items() if k not in seen]
    with open(path, "wb") as f:
        f.write("\n".join(lines).encode("utf-8") + b"\n" + mark + tail)
