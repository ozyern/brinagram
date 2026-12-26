"""Builds assets/fruitcake.attheme: Telegram's Night theme recoloured with Exhale's Fruitcake palette.

Greys move onto a cranberry-velvet ramp that ends in ivory, blues become cranberry; greens, reds, oranges and
translucent whites and blacks keep their meaning. Run from the repository root.
"""
import colorsys
import re

MAIN = "TMessagesProj/src/main/"
# lightness of a Night grey -> Fruitcake colour
RAMP = [(0, 0x21050C), (28, 0x2E0B14), (40, 0x3A101B), (58, 0x44161F), (90, 0x6B4A46), (130, 0x99807A),
        (165, 0xB9A096), (225, 0xEBDCD2), (255, 0xF8EEE6)]
CRANBERRY = 0xE85464

SET = {
    "windowBackgroundGray": 0xFF21050C, "windowBackgroundWhite": 0xFF2A0912, "actionBarDefault": 0xFF2A0912,
    "chat_wallpaper": 0xFF21050C, "divider": 0x14FFE8D6,
    "chat_inBubble": 0xFF3A101B, "chat_inBubbleSelected": 0xFF4A1824,
    "chat_outBubble": 0xFFB3263A, "chat_outBubbleSelected": 0xFF97203A,
    "chat_messagePanelBackground": 0xFF2E0B14, "chat_messagePanelSend": 0xFFE85464,
    "chats_unreadCounter": 0xFFC92838, "chats_unreadCounterMuted": 0xFF5A3A3C,
    "chats_actionBackground": 0xFFC92838, "chats_actionIcon": 0xFFFFFFFF,
    "featuredStickers_addButton": 0xFFC92838, "featuredStickers_addButtonPressed": 0xFFA81F2E,
    "featuredStickers_buttonText": 0xFFFFFFFF, "chats_archivePullDownBackgroundActive": 0xFFC92838,
    "chats_sentCheck": 0xFFF3D49B, "chats_sentReadCheck": 0xFFF3D49B, "chats_onlineCircle": 0xFF4BA670,
    "chat_serviceBackground": 0x8C16040A, "premiumGradientBackground1": 0xFF21050C,
    "premiumGradientBackground2": 0xFF21050C, "premiumGradientBackground3": 0xFF160408,
    "premiumGradientBackground4": 0xFF160408,
}
KEEP = re.compile(r"^(avatar_|statisticChartLine|color_|premium|text_Red|voipgroup|wallpaperFileOffset|gift_|key_chat_messagePanelVoiceLockShadow)")


def mix(a, b, t):
    return sum(round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * t) << s for s in (0, 8, 16))


def ramp(level):
    for (a, ca), (b, cb) in zip(RAMP, RAMP[1:]):
        if level <= b:
            return mix(ca, cb, (level - a) / (b - a))
    return RAMP[-1][1]


def recolour(argb):
    alpha, rgb = argb >> 24, argb & 0xFFFFFF
    r, g, b = rgb >> 16, rgb >> 8 & 255, rgb & 255
    hue, light, _ = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    spread = max(r, g, b) - min(r, g, b)
    if spread <= 28 or light < 0.2 and 160 < hue * 360 < 290:
        level = round(0.3 * r + 0.59 * g + 0.11 * b)
        # translucent greys lie over something already in the palette
        return argb if alpha < 255 and level < 60 else alpha << 24 | ramp(level)
    if 175 < hue * 360 < 290:
        rgb = mix(CRANBERRY, 0xF8EEE6, (light - 0.6) * 1.6) if light > 0.6 else mix(0x5A1420, CRANBERRY, min(1, max(0, light - 0.2) / 0.32))
        return alpha << 24 | rgb
    return argb


night = {}
for line in open(MAIN + "assets/night.attheme", encoding="utf8"):
    if "=" in line:
        key, value = line.strip().split("=", 1)
        if value.startswith("#"):
            night[key] = int(value[1:], 16) | (0xFF000000 if len(value) == 7 else 0)
        else:
            night[key] = int(value) & 0xFFFFFFFF

# keys Night leaves to the light theme's blue
java = open(MAIN + "java/org/telegram/ui/ActionBar/ThemeColors.java", encoding="utf8").read()
names = dict(re.findall(r'colorKeysMap\.put\((key_\w+), "(\w+)"\)', java))
for key, value in re.findall(r"defaultColors\[(key_\w+)\]\s*=\s*(\w+);", java):
    name = names.get(key)
    if name and name not in night:
        if value.startswith("TELEGRAM_COLOR"):
            night[name] = 0xFF000000 | CRANBERRY
        elif value.startswith("0x") and value.lower() != "0x0":
            argb = int(value, 16)
            hue, light, sat = colorsys.rgb_to_hls(*((argb >> s & 255) / 255 for s in (16, 8, 0)))
            if sat > 0.3 and 180 < hue * 360 < 240:
                night[name] = argb

out = {k: v if KEEP.match(k) else recolour(v) for k, v in night.items() if not k.startswith("voipgroup")}
out.update(SET)
with open(MAIN + "assets/fruitcake.attheme", "w", newline="\n", encoding="utf8") as f:
    for key, value in out.items():
        f.write(f"{key}={value - (1 << 32) if value >> 31 else value}\n")
print(len(out), "colours")
