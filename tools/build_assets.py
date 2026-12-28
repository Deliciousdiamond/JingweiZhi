#!/usr/bin/env python3
"""Convert downloaded SVG icons to Android vector drawables and render launcher icons."""
import glob
import math
import os
import re
import shutil
import xml.etree.ElementTree as ET

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.abspath(__file__))
PROJECT = os.path.normpath(os.path.join(ROOT, ".."))
RES = os.path.join(PROJECT, "app", "res")
SVG_DIR = os.path.join(ROOT, ".cache", "icons")

ICON_NAMES = [
    "refresh", "share", "arrow_back", "content_copy", "open_in_new", "arrow_forward",
    "arrow_upward", "check", "close", "my_location", "public", "schedule", "payments",
    "translate", "menu_book", "auto_stories", "travel_explore", "cloud_off", "wifi_off",
    "info", "lock", "radar", "groups", "landscape", "wb_sunny", "dark_mode", "cell_tower",
    "location_on", "flag", "history_edu", "article", "insights", "chevron_right", "explore",
    "location_city", "account_balance", "currency_exchange", "signal_cellular_alt",
    "satellite_alt", "router", "fingerprint", "speed", "straighten", "thermostat",
    "error", "sync", "verified", "light_mode",
]


def build_vectors():
    out = os.path.join(RES, "drawable")
    os.makedirs(out, exist_ok=True)
    for name in ICON_NAMES:
        src = os.path.join(SVG_DIR, name + ".svg")
        if not os.path.exists(src):
            print("missing svg:", name)
            continue
        root = ET.parse(src).getroot()
        paths = [e for e in root.iter() if e.tag.endswith("path")]
        lines = [
            '<?xml version="1.0" encoding="utf-8"?>',
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
            '    android:width="24dp"',
            '    android:height="24dp"',
            '    android:viewportWidth="24"',
            '    android:viewportHeight="24">',
        ]
        for p in paths:
            d = p.attrib.get("d", "").strip()
            fill_type = p.attrib.get("fill-rule", "nonzero")
            if d:
                lines.append('    <path')
                lines.append('        android:fillColor="#FF000000"')
                if fill_type == "evenodd":
                    lines.append('        android:fillType="evenOdd"')
                lines.append('        android:pathData="%s" />' % d)
        lines.append("</vector>")
        with open(os.path.join(out, "ic_%s.xml" % name), "w", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")
    print("vectors:", len(ICON_NAMES))


def _radial_alpha(size, center, radius, peak, power=1.6):
    """Soft radial alpha layer as an L image."""
    layer = Image.new("L", size, 0)
    px = layer.load()
    w, h = size
    cx, cy = center
    for y in range(h):
        dy = (y - cy) / radius
        for x in range(w):
            d = math.hypot((x - cx) / radius, dy)
            if d < 1.0:
                px[x, y] = int(peak * (1.0 - d) ** power)
    return layer


def _background(size=1024):
    """Deep navy background with two soft aurora glows and a faint dot grid."""
    base = Image.new("RGBA", (size, size), (8, 13, 23, 255))
    glows = [
        ((int(size * 0.78), int(size * 0.23)), int(size * 0.62), (72, 213, 184), 150),
        ((int(size * 0.22), int(size * 0.82)), int(size * 0.58), (96, 108, 255), 110),
        ((int(size * 0.45), int(size * 0.08)), int(size * 0.42), (255, 190, 110), 45),
    ]
    for center, radius, rgb, peak in glows:
        mask = _radial_alpha((size, size), center, radius, peak, 1.7)
        layer = Image.new("RGBA", (size, size), rgb + (0,))
        layer.putalpha(mask)
        base = Image.alpha_composite(base, layer)
    dots = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(dots)
    step = size // 18
    for gy in range(step // 2, size, step):
        for gx in range(step // 2, size, step):
            d.ellipse((gx - 2, gy - 2, gx + 2, gy + 2), fill=(255, 255, 255, 20))
    base = Image.alpha_composite(base, dots)
    return base


def _arc_gradient(draw, bbox, width, colors, start=0, end=360, steps=180):
    """Draw a smooth multi-segment arc with a horizontal gradient."""
    x0, y0, x1, y1 = bbox

    def col(t):
        pos = t * (len(colors) - 1)
        i = min(int(pos), len(colors) - 2)
        f = pos - i
        a, b = colors[i], colors[i + 1]
        return tuple(int(a[k] + (b[k] - a[k]) * f) for k in range(4))

    for i in range(steps):
        s = start + (end - start) * i / steps
        e = start + (end - start) * (i + 1) / steps + 0.8
        # Colour follows horizontal position for a nice sheen.
        t = 0.5 - 0.5 * math.cos(math.radians((s + e) / 2 - 90))
        draw.arc(bbox, s, e, fill=col(t), width=width)


def _globe_foreground(size=1024):
    """Globe, orbital ring and a warm location beacon."""
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    c = size // 2
    r = int(size * 0.235)
    bbox = (c - r, c - r, c + r, c + r)

    # Soft inner glow
    glow_mask = _radial_alpha((size, size), (c, c), int(r * 1.35), 125, 2.0)
    glow = Image.new("RGBA", (size, size), (45, 196, 170, 0))
    glow.putalpha(glow_mask)
    layer = Image.alpha_composite(layer, glow)

    # Translucent globe fill
    body = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    bd = ImageDraw.Draw(body)
    bd.ellipse(bbox, fill=(13, 38, 52, 195))
    layer = Image.alpha_composite(layer, body)

    # Grid clipped to the globe
    grid = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grid)
    line_col = (150, 244, 224, 150)
    line_soft = (150, 244, 224, 105)
    # Parallels
    for frac in (-0.62, -0.3, 0.0, 0.3, 0.62):
        yy = c + int(r * frac)
        half = math.sqrt(max(0.0, r * r - (yy - c) ** 2))
        gd.line((c - half, yy, c + half, yy), fill=line_soft, width=int(size * 0.006))
    # Meridians
    for k in (0.32, 0.62, 0.9):
        rx = int(r * k)
        gd.ellipse((c - rx, c - r, c + rx, c + r), outline=line_col, width=int(size * 0.006))
    gd.line((c, c - r, c, c + r), fill=line_soft, width=int(size * 0.005))
    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    md.ellipse((c - r + int(size * 0.009), c - r + int(size * 0.009),
                c + r - int(size * 0.009), c + r - int(size * 0.009)), fill=255)
    layer = Image.alpha_composite(layer, Image.composite(grid, Image.new("RGBA", (size, size), (0, 0, 0, 0)), mask))

    # Bright globe rim
    rim = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rim)
    _arc_gradient(rd, bbox, int(size * 0.024), [
        (190, 255, 235, 255), (111, 224, 255, 255), (132, 160, 255, 230), (155, 255, 226, 255),
    ])
    layer = Image.alpha_composite(layer, rim)

    # Orbit ring (rotated ellipse)
    orbit = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    od = ImageDraw.Draw(orbit)
    ob = (c - int(size * 0.365), c - int(size * 0.15), c + int(size * 0.365), c + int(size * 0.15))
    od.ellipse(ob, outline=(255, 208, 139, 200), width=int(size * 0.018))
    # Small satellite on the orbit
    od.ellipse((c - int(size * 0.305), c - int(size * 0.132),
                c - int(size * 0.262), c - int(size * 0.089)), fill=(255, 226, 176, 255))
    orbit = orbit.rotate(-24, resample=Image.BICUBIC, center=(c, c))
    layer = Image.alpha_composite(layer, orbit)

    # Location beacon on the upper-right of the globe
    bx, by = int(c + r * 0.50), int(c - r * 0.36)
    beacon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    bd2 = ImageDraw.Draw(beacon)
    rr = int(size * 0.070)
    bd2.ellipse((bx - rr, by - rr, bx + rr, by + rr), fill=(255, 208, 139, 48))
    ro = int(size * 0.046)
    bd2.ellipse((bx - ro, by - ro, bx + ro, by + ro), fill=(255, 208, 139, 255))
    ri = int(size * 0.020)
    bd2.ellipse((bx - ri, by - ri, bx + ri, by + ri), fill=(255, 250, 235, 255))
    # A tiny tail to read as a pin
    bd2.polygon([(bx - int(size * 0.036), by + int(size * 0.022)),
                 (bx + int(size * 0.036), by + int(size * 0.022)),
                 (bx, by + int(size * 0.105))], fill=(255, 208, 139, 255))
    layer = Image.alpha_composite(layer, beacon)
    return layer


def _rounded_mask(size, radius, circle=False):
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    if circle:
        d.ellipse((0, 0, size - 1, size - 1), fill=255)
    else:
        d.rounded_rectangle((0, 0, size - 1, size - 1), radius=radius, fill=255)
    return mask


def build_launcher():
    size = 1024
    bg = _background(size)
    fg = _globe_foreground(size)

    # Adaptive icon layers (432x432, transparent foreground)
    nodpi = os.path.join(RES, "drawable-nodpi")
    os.makedirs(nodpi, exist_ok=True)
    bg.convert("RGB").resize((432, 432), Image.LANCZOS).save(os.path.join(nodpi, "ic_launcher_background.png"), optimize=True)
    fg.resize((432, 432), Image.LANCZOS).save(os.path.join(nodpi, "ic_launcher_foreground.png"), optimize=True)

    # Legacy icons: rounded square + circular round icon
    full = Image.alpha_composite(bg, fg)
    densities = {
        "mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192,
    }
    for density, px in densities.items():
        folder = os.path.join(RES, "mipmap-" + density)
        os.makedirs(folder, exist_ok=True)
        for name, circle in (("ic_launcher.png", False), ("ic_launcher_round.png", True)):
            out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
            # Legacy launchers sometimes crop; add a bit of breathing room.
            pad = int(size * 0.02)
            scaled = full.resize((size - 2 * pad, size - 2 * pad), Image.LANCZOS)
            out.alpha_composite(scaled, (pad, pad))
            mask = _rounded_mask(size, int(size * 0.24), circle)
            out.putalpha(mask)
            out.resize((px, px), Image.LANCZOS).save(os.path.join(folder, name), optimize=True)

    # Monochrome-ish large preview for docs / README
    docs = os.path.join(PROJECT, "docs")
    os.makedirs(docs, exist_ok=True)
    icon512 = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    icon512.alpha_composite(full)
    icon512.putalpha(_rounded_mask(size, int(size * 0.24), False))
    icon512.resize((512, 512), Image.LANCZOS).save(os.path.join(docs, "icon-512.png"), optimize=True)
    full.resize((320, 320), Image.LANCZOS).save(os.path.join(docs, "icon-preview.png"), optimize=True)
    print("launcher icons + preview written")


def build_adaptive_xml():
    folder = os.path.join(RES, "mipmap-anydpi-v26")
    os.makedirs(folder, exist_ok=True)
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(folder, name), "w", encoding="utf-8") as f:
            f.write(
                '<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@drawable/ic_launcher_background" />\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
                '</adaptive-icon>\n'
            )


if __name__ == "__main__":
    build_vectors()
    build_launcher()
    build_adaptive_xml()
    print("assets built")
