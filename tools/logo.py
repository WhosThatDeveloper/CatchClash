"""Draws the mod logo (256x256): a gold trophy over two crossed sabres-of-light, on a dusk-blue tile. Original art.
Usage: uv run --with pillow python -I tools/logo.py <out.png>"""
import sys, math
from PIL import Image, ImageDraw, ImageFilter

S = 4  # supersample
W = 256 * S
img = Image.new('RGBA', (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

def rr(box, r, fill):
    d.rounded_rectangle([v * S for v in box], radius=r * S, fill=fill)

# Tile with a soft vertical gradient.
tile = Image.new('RGBA', (W, W))
td = ImageDraw.Draw(tile)
for y in range(W):
    t = y / W
    c = (int(34 + 30 * t), int(38 + 18 * t), int(78 - 10 * t), 255)
    td.line([(0, y), (W, y)], fill=c)
mask = Image.new('L', (W, W), 0)
ImageDraw.Draw(mask).rounded_rectangle([8 * S, 8 * S, 248 * S, 248 * S], radius=44 * S, fill=255)
img.paste(tile, (0, 0), mask)

# Two crossed streaks behind the trophy.
def streak(angle, col):
    cx, cy, L, w = 128, 124, 112, 9
    a = math.radians(angle)
    dx, dy = math.cos(a) * L, math.sin(a) * L
    nx, ny = -math.sin(a) * w, math.cos(a) * w
    pts = [(cx - dx + nx, cy - dy + ny), (cx + dx + nx * 0.2, cy + dy + ny * 0.2), (cx + dx - nx * 0.2, cy + dy - ny * 0.2), (cx - dx - nx, cy - dy - ny)]
    d.polygon([(x * S, y * S) for x, y in pts], fill=col)
streak(-45, (255, 140, 60, 235))
streak(225 - 90, (110, 170, 255, 235))

# Trophy.
gold, dark = (255, 196, 54, 255), (214, 136, 30, 255)
d.ellipse([70 * S, 44 * S, 186 * S, 150 * S], fill=dark)               # cup back
d.pieslice([74 * S, 20 * S, 182 * S, 146 * S], 0, 180, fill=gold)       # cup bowl
d.rectangle([74 * S, 44 * S, 182 * S, 84 * S], fill=gold)
d.ellipse([74 * S, 34 * S, 182 * S, 56 * S], fill=(255, 226, 120, 255))  # rim
d.ellipse([84 * S, 38 * S, 172 * S, 52 * S], fill=dark)
for side in (-1, 1):                                                    # handles
    x0 = 128 + side * 60
    d.arc([(x0 - 22) * S, 52 * S, (x0 + 22) * S, 104 * S], 90 if side > 0 else -90 + 180, 270 if side > 0 else 90 + 180, fill=gold, width=9 * S)
d.rectangle([118 * S, 144 * S, 138 * S, 176 * S], fill=dark)            # stem
rr([92, 174, 164, 192], 5, gold)                                        # base
rr([84, 190, 172, 212], 6, dark)
# Star on the cup.
cx, cy, R, r = 128, 98, 22, 9
pts = []
for i in range(10):
    a = math.radians(-90 + i * 36)
    rad = R if i % 2 == 0 else r
    pts.append(((cx + rad * math.cos(a)) * S, (cy + rad * math.sin(a)) * S))
d.polygon(pts, fill=(255, 250, 225, 255))

img = img.resize((256, 256), Image.LANCZOS)
img.save(sys.argv[1])
