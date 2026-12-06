"""Builds the Ultima Ratio logo from a Blockbench render (navy + EU star ring + Leclerc XLR).
Usage: python tools/make_logo.py <render.png>  -> src/main/resources/logo.png"""
import sys
from PIL import Image, ImageDraw, ImageFont

NAVY = (30, 29, 63)
src = Image.open(sys.argv[1]).convert("RGBA").crop((8, 50, 766, 760))  # drop the viewport border and some empty sky
W, H = src.size
out = Image.new("RGBA", (W, H + 135), NAVY)
out.paste(src, (0, 0))
d = ImageDraw.Draw(out)

def font(size, style):
    f = ImageFont.truetype("C:/Windows/Fonts/bahnschrift.ttf", size)
    f.set_variation_by_name(style)
    return f

def centred(y, text, f, fill, spacing=0):
    # manual letter spacing: PIL has none
    widths = [d.textlength(c, font=f) for c in text]
    x = (W - sum(widths) - spacing * (len(text) - 1)) / 2
    for c, w in zip(text, widths):
        d.text((x, y), c, font=f, fill=fill)
        x += w + spacing

def tricolore(y, h):
    # French bleu-blanc-rouge band: the mod is mostly French vehicles
    x0, x1 = 60, W - 60
    third = (x1 - x0) / 3
    for i, c in enumerate([(0, 85, 164), (255, 255, 255), (239, 65, 53)]):
        d.rectangle((x0 + i * third, y, x0 + (i + 1) * third, y + h), fill=c)

tricolore(H + 6, 10)
centred(H + 38, "ULTIMA RATIO", font(66, b"Light"), (255, 255, 255), 14)
out.convert("RGB").save("src/main/resources/logo.png")

# title alone on transparent background, for composing other formats (e.g. the square CurseForge icon)
title = Image.new("RGBA", (W, 125), (0, 0, 0, 0))
d = ImageDraw.Draw(title)
tricolore(6, 10)
centred(38, "ULTIMA RATIO", font(66, b"Light"), (255, 255, 255), 14)
title.crop(title.getbbox()).save("docs/logo_title.png")
