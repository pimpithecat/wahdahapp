#!/usr/bin/env python3
"""Render the launcher's widget preview images from the app's own widget tokens.

These are the drawables Android shows in the widget picker (`android:previewImage`). They are
generated, not hand-drawn: run this script after a token change and commit the PNGs. The colours
are the Deep Teal widget palette from the design system (§7.2):

    background gradient  #006A77 -> #004E59 -> #041014
    primary text         #EAF4F6
    footer / accent      #F5DB56
    gold pill            #24F2D224 (14 % alpha over the gradient)

Usage: python3 tools/render-widget-previews.py
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
FONT_DIR = ROOT / "shared/src/commonMain/composeResources/font"
OUT_DIR = ROOT / "androidApp/src/main/res/drawable-nodpi"

TOKENS = {
    "gradient_top": (0x00, 0x6A, 0x77),
    "gradient_mid": (0x00, 0x4E, 0x59),
    "gradient_bottom": (0x04, 0x10, 0x14),
    "ink": (0xEA, 0xF4, 0xF6),
    "muted": (0x7F, 0x9C, 0xA3),
    "gold": (0xF5, 0xDB, 0x56),
    "pill": (0xF2, 0xD2, 0x24, 0x24),
}

RADIUS = 34


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONT_DIR / name), size)


def gradient(size: tuple[int, int]) -> Image.Image:
    w, h = size
    top, mid, bottom = TOKENS["gradient_top"], TOKENS["gradient_mid"], TOKENS["gradient_bottom"]
    img = Image.new("RGBA", size)
    px = img.load()
    for y in range(h):
        f = y / max(1, h - 1)
        if f < 0.55:
            f = f / 0.55
            a, b = top, mid
        else:
            f = (f - 0.55) / 0.45
            a, b = mid, bottom
        c = tuple(round(a[i] + (b[i] - a[i]) * f) for i in range(3))
        for x in range(w):
            px[x, y] = (*c, 255)
    return img


def rounded(img: Image.Image) -> Image.Image:
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), RADIUS, fill=255)
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.paste(img, (0, 0), mask)
    return out


def canvas(size: tuple[int, int]) -> tuple[Image.Image, ImageDraw.ImageDraw]:
    return rounded(gradient(size)), None  # draw is created after paste


def pill(img: Image.Image, draw: ImageDraw.ImageDraw, xy: tuple[int, int], text: str, f: ImageFont.FreeTypeFont) -> None:
    l, t, r, b = draw.textbbox(xy, text, font=f)
    pad_x, pad_y = 16, 7
    box = (l - pad_x, t - pad_y, r + pad_x, b + pad_y)
    overlay = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(overlay).rounded_rectangle(
        box, radius=(box[3] - box[1]) // 2, fill=TOKENS["pill"],
    )
    img.alpha_composite(overlay)
    draw.text(xy, text, font=f, fill=TOKENS["gold"])


def small() -> Image.Image:
    img = gradient((376, 500))
    d = ImageDraw.Draw(img)
    d.text((40, 64), "Maghrib in", font=font("Manrope-SemiBold.ttf", 22), fill=TOKENS["gold"])
    d.text((40, 100), "0:21", font=font("Manrope-Light.ttf", 76), fill=TOKENS["ink"])
    d.text((40, 196), "18:32", font=font("Manrope-Regular.ttf", 26), fill=TOKENS["muted"])
    pill(img, d, (40, 404), "Wahdah", font("Manrope-SemiBold.ttf", 18))
    return rounded(img)


def rows() -> Image.Image:
    img = gradient((582, 500))
    d = ImageDraw.Draw(img)
    d.text((34, 62), "Maghrib in", font=font("Manrope-SemiBold.ttf", 22), fill=TOKENS["gold"])
    d.text((34, 98), "0:21", font=font("Manrope-Light.ttf", 74), fill=TOKENS["ink"])
    d.text((34, 192), "18:32", font=font("Manrope-Regular.ttf", 24), fill=TOKENS["muted"])
    pill(img, d, (34, 406), "Wahdah", font("Manrope-SemiBold.ttf", 18))

    items = [("Fajr", "5:35"), ("Dhuhr", "12:46"), ("Asr", "16:03"), ("Maghrib", "18:32"), ("Isha", "19:50")]
    y = 56
    for name, clock in items:
        active = name == "Maghrib"
        color = TOKENS["gold"] if active else TOKENS["ink"]
        d.text((300, y), name, font=font("Manrope-SemiBold.ttf" if active else "Manrope-Regular.ttf", 24), fill=color)
        d.text((486, y), clock, font=font("Manrope-SemiBold.ttf" if active else "Manrope-Regular.ttf", 24), fill=color)
        y += 58
    return rounded(img)


def ayah() -> Image.Image:
    img = gradient((640, 624))
    d = ImageDraw.Draw(img)
    pill(img, d, (40, 44), "Ayat Hari Ini", font("Manrope-SemiBold.ttf", 18))

    arabic_font = ImageFont.truetype(str(FONT_DIR / "uthmanic_hafs.ttf"), 42)
    arabic = "وَمَن يَتَّقِ اللَّهَ يَجْعَل لَّهُ مَخْرَجًا"
    d.multiline_text(
        (320, 168), arabic, font=arabic_font, fill=TOKENS["ink"], anchor="ma", align="center",
        direction="rtl", language="ar", spacing=18,
    )
    translation = "And whoever fears Allah —\nHe will make for him a way out."
    d.multiline_text(
        (40, 330), translation, font=font("Manrope-Regular.ttf", 30), fill=TOKENS["ink"],
        anchor="la", align="left", spacing=14,
    )
    d.text((40, 528), "At-Talaq · 65:2", font=font("Manrope-SemiBold.ttf", 24), fill=TOKENS["gold"])
    return rounded(img)


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    small().save(OUT_DIR / "widget_preview_small.png")
    rows().save(OUT_DIR / "widget_preview_medium.png")
    ayah().save(OUT_DIR / "widget_ayah_preview.png")
    print("wrote widget_preview_small.png, widget_preview_medium.png, widget_ayah_preview.png")


if __name__ == "__main__":
    main()
