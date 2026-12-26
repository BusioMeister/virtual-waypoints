from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).parent / "pack/assets/virtualwaypoints/textures/font/waypoint_icons.png"
INK = "#26372b"
BRASS = "#d1a34b"
PARCHMENT = "#f4e3b2"
MOSS = "#71885b"
TEAL = "#62a891"
PALE = "#fff2c2"

image = Image.new("RGBA", (16 * 8, 16), (0, 0, 0, 0))

def cell(index):
    return ImageDraw.Draw(image), index * 16

# U+E000 — map pin
d, x = cell(0)
d.polygon([(x+7, 15), (x+3, 8), (x+3, 5), (x+5, 2), (x+8, 1),
           (x+11, 2), (x+13, 5), (x+13, 8), (x+9, 15)], fill=INK)
d.polygon([(x+8, 13), (x+5, 8), (x+5, 5), (x+7, 3), (x+9, 3),
           (x+11, 5), (x+11, 8)], fill=BRASS)
d.rectangle((x+7, 5, x+9, 7), fill=INK)

# U+E001 — check/save
d, x = cell(1)
d.rectangle((x+2, 2, x+13, 13), fill=INK)
d.polygon([(x+4, 8), (x+6, 6), (x+8, 8), (x+12, 4), (x+14, 6),
           (x+8, 12)], fill=TEAL)

# U+E002 — folded map
d, x = cell(2)
d.polygon([(x+1, 3), (x+5, 1), (x+10, 3), (x+14, 1), (x+14, 12),
           (x+10, 14), (x+5, 12), (x+1, 14)], fill=INK)
d.polygon([(x+3, 4), (x+5, 3), (x+5, 10), (x+3, 11)], fill=PARCHMENT)
d.polygon([(x+7, 4), (x+9, 5), (x+9, 12), (x+7, 11)], fill=MOSS)
d.polygon([(x+11, 5), (x+13, 4), (x+13, 10), (x+11, 11)], fill=PARCHMENT)

# U+E003 — compass rose
d, x = cell(3)
d.ellipse((x+1, 1, x+14, 14), fill=INK, outline=BRASS)
d.ellipse((x+3, 3, x+12, 12), fill=MOSS)
d.polygon([(x+8, 2), (x+10, 8), (x+8, 7), (x+6, 8)], fill=PALE)
d.polygon([(x+8, 14), (x+6, 8), (x+8, 9), (x+10, 8)], fill=BRASS)
d.rectangle((x+7, 7, x+9, 9), fill=INK)

# U+E004 — add
d, x = cell(4)
d.rectangle((x+6, 2, x+9, 14), fill=INK)
d.rectangle((x+2, 6, x+13, 9), fill=INK)
d.rectangle((x+7, 3, x+8, 13), fill=BRASS)
d.rectangle((x+3, 7, x+12, 8), fill=BRASS)

# U+E005 — edit
d, x = cell(5)
d.polygon([(x+2, 11), (x+10, 3), (x+13, 6), (x+5, 14), (x+2, 14)], fill=INK)
d.polygon([(x+4, 11), (x+10, 5), (x+11, 6), (x+5, 12)], fill=BRASS)
d.polygon([(x+10, 3), (x+12, 1), (x+15, 4), (x+13, 6)], fill=PALE)

# U+E006 — remove/trash
d, x = cell(6)
d.rectangle((x+4, 4, x+12, 14), fill=INK)
d.rectangle((x+5, 6, x+11, 12), fill=MOSS)
d.rectangle((x+3, 2, x+13, 4), fill=BRASS)
d.rectangle((x+6, 1, x+10, 2), fill=INK)
d.rectangle((x+7, 7, x+8, 11), fill=PALE)
d.rectangle((x+10, 7, x+11, 11), fill=PALE)

# U+E007 — home
d, x = cell(7)
d.polygon([(x+1, 7), (x+8, 1), (x+15, 7), (x+13, 9), (x+8, 4), (x+3, 9)], fill=INK)
d.rectangle((x+3, 7, x+13, 14), fill=INK)
d.rectangle((x+5, 8, x+11, 13), fill=PARCHMENT)
d.rectangle((x+7, 10, x+9, 13), fill=MOSS)

OUT.parent.mkdir(parents=True, exist_ok=True)
image.save(OUT)
print(OUT)
