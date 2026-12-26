"""Writes the app's button and menu icons as vectors in Exhale's hand: 24 units, 2 unit round strokes.

Paths are Exhale's own drawables where it has the icon, otherwise Lucide's (https://lucide.dev, ISC License),
which Exhale's come from. Each one replaces the picture of the same name. Run from the repository root.
"""
import glob
import os

RES = "TMessagesProj/src/main/res/"
X = "M18 6 6 18|m6 6 12 12"
CHEVRON = "M15 4.5 7.5 12 15 19.5"
SEARCH = "M18.5 11a7.5 7.5 0 1 1-15 0 7.5 7.5 0 0 1 15 0Z|M20.7 20.7l-4.35-4.35"
BELL = "M10.268 21a2 2 0 0 0 3.464 0|M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326"
DOT = "a1.7 1.7 0 1 0 3.4 0 1.7 1.7 0 1 0-3.4 0Z"
CIRCLE = "M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0Z"

# name -> strokes, and optionally width or a filled path
ICONS = {
    "ic_ab_back": (CHEVRON, 2.3),
    "msg_arrow_back": (CHEVRON, 2.3),
    "ic_ab_other": ("", 0, f"M3.8 12{DOT}M10.3 12{DOT}M16.8 12{DOT}"),
    "ic_ab_done": ("M20 6 9 17l-5-5", 2.2),
    "ic_ab_close": (X, 2.2),
    "ic_close_white": (X, 2.2),
    "msg_close": ("M17 7 7 17|m7 7 10 10", 2.0),
    "msg_search": (SEARCH, 2.0),
    "outline_header_search": (SEARCH, 2.2),
    "msg_arrowright": ("m9 18 6-6-6-6", 2.2),
    "msg_add": ("M5 12h14|M12 5v14", 2.0),
    "msg_edit": ("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z|m15 5 4 4", 2.0),
    "msg_delete": ("M3 6h18|M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6|M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2|M10 11v6|M14 11v6", 2.0),
    "msg_copy": ("M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2Z|M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2", 2.0),
    "msg_share": ("m13 5 8 7-8 7v-4.2C8 14.8 4.8 16.4 3 19.500 3.500 13.500 7 9.300 13 9z", 2.0),
    "msg_forward": ("m15 14 5-5-5-5|M4 20v-7a4 4 0 0 1 4-4h12", 2.0),
    "msg_shareout": ("M12 2v13|m16 6-4-4-4 4|M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8", 2.0),
    "msg_download": ("M12 15V3|M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4|m7 10 5 5 5-5", 2.0),
    "msg_link": ("M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71|M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71", 2.0),
    "msg_link2": ("M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71|M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71", 2.0),
    "msg_info": (CIRCLE + "|M12 16v-4|M12 8h.01", 2.0),
    "msg_cancel": (CIRCLE + "|m15 9-6 6|m9 9 6 6", 2.0),
    "msg_settings": ("M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915|M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z", 2.0),
    "msg_calls": ("M13.832 16.568a1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 6.392 6.384", 2.0),
    "msg_notifications": (BELL, 2.0),
    "msg_mute": ("M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z|m22 9-6 6|m16 9 6 6", 2.0),
    "msg_unmute": ("M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z|M16 9a5 5 0 0 1 0 6|M19.364 18.364a9 9 0 0 0 0-12.728", 2.0),
    "msg_pin": ("M12 17v5|M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z", 2.0),
    "msg_leave": ("m16 17 5-5-5-5|M21 12H9|M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4", 2.0),
    "msg_contact_add": ("M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2|M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z|M19 8v6|M22 11h-6", 2.0),
    "msg_openprofile": (CIRCLE + "|M7 20.662V19a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v1.662|M15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z", 2.0),
    "msg_groups": ("M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2|M16 3.128a4 4 0 0 1 0 7.744|M22 21v-2a4 4 0 0 0-3-3.87|M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z", 2.0),
    "msg_gallery": ("M10.3 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v10l-3.1-3.1a2 2 0 0 0-2.814.014L6 21|m14 19 3 3v-5.5|m17 22 3-3|M11 9a2 2 0 1 1-4 0 2 2 0 0 1 4 0Z", 2.0),
    "msg_retry": ("M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8|M21 3v5h-5|M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16|M8 16H3v5", 2.0),
    "msg_home": ("M12.662 21H5a2 2 0 0 1-2-2v-9a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v2.475|M14.959 12.717A1 1 0 0 0 14 12h-4a1 1 0 0 0-1 1v8|M15 18h6|M18 15v6", 2.0),
    "msg_archive": ("M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z|M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8|M12 11.500v6|m9.500 15 2.500 2.500 2.500-2.500", 2.0),
    "msg_calendar2": ("M8 2v4|M16 2v4|M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z|M3 10h18", 2.0),
}
# smiles_inputsearch is drawn smaller inside its fields
SMALL = {"smiles_inputsearch": (SEARCH, 2.0)}

HEAD = ('<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="24dp"\n    android:height="24dp"\n'
        '    android:viewportWidth="24"\n    android:viewportHeight="24">\n')


def draw(strokes, width, fill=None):
    out = ""
    for path in filter(None, strokes.split("|")):
        out += (f'    <path\n        android:pathData="{path}"\n        android:strokeColor="#FFFFFFFF"\n        android:strokeWidth="{width}"\n'
                '        android:strokeLineCap="round"\n        android:strokeLineJoin="round" />\n')
    if fill:
        out += f'    <path\n        android:fillColor="#FFFFFFFF"\n        android:pathData="{fill}" />\n'
    return out


for name, icon in {**ICONS, **SMALL}.items():
    for old in glob.glob(f"{RES}drawable*/{name}.*"):
        os.remove(old)
    body = draw(*icon)
    if name in SMALL:
        body = ('    <group\n        android:pivotX="12"\n        android:pivotY="12"\n        android:scaleX="0.8"\n        android:scaleY="0.8">\n'
                + body.replace("    <path", "        <path").replace("        android:", "            android:").replace('            android:pivot', '        android:pivot')
                + "    </group>\n")
    with open(f"{RES}drawable/{name}.xml", "w", newline="\n", encoding="utf8") as f:
        f.write(HEAD + body + "</vector>\n")
print(len(ICONS) + len(SMALL), "icons")
