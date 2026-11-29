"""Builds docs/images/hero.png from the four screenshots in docs/images. uv run --with pillow python -I tools/hero.py"""
import sys
from PIL import Image, ImageDraw, ImageFont

D = 'docs/images/'
W = 800
font = ImageFont.truetype(sys.argv[1] if len(sys.argv) > 1 else 'arial.ttf', 26)
cols = [('Pixelmon', 'pixelmon'), ('Cobblemon', 'cobblemon')]
lives = [Image.open(D + f'{k}-live.png').convert('RGB').resize((W, 450), Image.LANCZOS) for _, k in cols]
results = [Image.open(D + f'{k}-results.png').convert('RGB') for _, k in cols]
results = [r.resize((W, round(r.height * W / r.width)), Image.LANCZOS) for r in results]
cap, gap = 44, 8
h = cap + 450 + gap + max(r.height for r in results)
out = Image.new('RGB', (W * 2 + gap, h), (24, 22, 30))
draw = ImageDraw.Draw(out)
for i, (label, _) in enumerate(cols):
    x = i * (W + gap)
    draw.text((x + W // 2, cap // 2), label, fill=(255, 181, 46), font=font, anchor='mm')
    out.paste(lives[i], (x, cap))
    out.paste(results[i], (x, cap + 450 + gap))
out.save(D + 'hero.png', optimize=True)
print(out.size)
