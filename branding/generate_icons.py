"""
Regenerates every platform's launcher/app icon from a single source image.
Run this again whenever branding/app_icon_source.png changes — don't hand-edit
the generated icon files directly, they'll just get overwritten next run.

Usage: python3 branding/generate_icons.py
Requires: pip install Pillow --break-system-packages
"""
import os
from PIL import Image, ImageDraw, ImageOps

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = Image.open(os.path.join(ROOT, "branding/app_icon_source.png")).convert("RGBA")
# Ignore transparent padding in the source artwork so the mark is not needlessly
# shrunk inside Android's already-masked launcher icon viewport.
_ALPHA_BOUNDS = SRC.getchannel("A").getbbox()
ICON_ART = SRC.crop(_ALPHA_BOUNDS) if _ALPHA_BOUNDS else SRC


def android_icons():
    sizes = {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96, "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}
    for folder, size in sizes.items():
        out = os.path.join(ROOT, f"androidApp/src/main/res/{folder}")
        os.makedirs(out, exist_ok=True)
        canvas = Image.new("RGBA", (size, size), (11, 31, 58, 255))
        legacy_art = ImageOps.contain(ICON_ART, (int(size * 0.88), int(size * 0.88)), Image.LANCZOS)
        legacy_offset = ((size - legacy_art.width) // 2, (size - legacy_art.height) // 2)
        canvas.paste(legacy_art, legacy_offset, legacy_art)
        canvas.save(f"{out}/ic_launcher.png")
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, size, size), fill=255)
        round_icon = Image.new("RGBA", (size, size), (11, 31, 58, 255))
        round_icon.paste(canvas, (0, 0), mask)
        round_icon.save(f"{out}/ic_launcher_round.png")

    adaptive = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
    for density, canvas_size in adaptive.items():
        out = os.path.join(ROOT, f"androidApp/src/main/res/mipmap-{density}")
        safe_zone = int(canvas_size * 0.66)
        fg = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
        inner = ImageOps.contain(ICON_ART, (safe_zone, safe_zone), Image.LANCZOS)
        offset = ((canvas_size - inner.width) // 2, (canvas_size - inner.height) // 2)
        fg.paste(inner, offset, inner)
        fg.save(f"{out}/ic_launcher_foreground.png")


def desktop_icons():
    out = os.path.join(ROOT, "desktopApp/src/jvmMain/resources")
    os.makedirs(out, exist_ok=True)
    SRC.resize((512, 512), Image.LANCZOS).save(f"{out}/app_icon.png")
    SRC.save(f"{out}/app_icon.ico", sizes=[(16, 16), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
    SRC.save(f"{out}/app_icon.icns")


def ios_icons():
    out = os.path.join(ROOT, "iosApp/iosApp/Assets.xcassets/AppIcon.appiconset")
    os.makedirs(out, exist_ok=True)
    sizes = [
        ("Icon-20@2x.png", 40), ("Icon-20@3x.png", 60), ("Icon-29@2x.png", 58), ("Icon-29@3x.png", 87),
        ("Icon-40@2x.png", 80), ("Icon-40@3x.png", 120), ("Icon-60@2x.png", 120), ("Icon-60@3x.png", 180),
        ("Icon-76.png", 76), ("Icon-76@2x.png", 152), ("Icon-83.5@2x.png", 167), ("Icon-1024.png", 1024),
    ]
    for filename, size in sizes:
        SRC.resize((size, size), Image.LANCZOS).save(f"{out}/{filename}")


if __name__ == "__main__":
    android_icons()
    desktop_icons()
    ios_icons()
    print("Icons regenerated for Android, Desktop, and iOS from branding/app_icon_source.png")
