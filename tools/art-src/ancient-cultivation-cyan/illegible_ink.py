"""Generate a fixed, blurred ink atlas for unreadable gaps in the cultivation fragment."""
from pathlib import Path
import random

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[3]
OUTPUT = ROOT / 'src/main/resources/assets/tinkersnewlife/textures/item/ancient_cultivation_illegible_ink.png'
TILE = 16

if OUTPUT.exists():
    raise FileExistsError(f'Refusing to overwrite existing asset: {OUTPUT}')

font = ImageFont.truetype('C:/Windows/Fonts/simsun.ttc', 13)
atlas = Image.new('RGBA', (TILE * 16, TILE), (255, 255, 255, 0))
randomizer = random.Random(1655)
# These supply stroke shapes only. Damage removes the identity of each glyph.
for index, character in enumerate('霄寰璇阙晦罡篆箓魄朔渺蕴翳溟缈罔'):
    ink = Image.new('L', (TILE, TILE), 0)
    draw = ImageDraw.Draw(ink)
    draw.text((1, 0), character, font=font, fill=155)
    for _ in range(5):
        x, y = randomizer.randrange(2, 13), randomizer.randrange(3, 14)
        draw.rectangle((x, y, x + randomizer.randrange(1, 4), y + 1), fill=0)
    ink = ink.filter(ImageFilter.GaussianBlur(1.15))
    tile = Image.new('RGBA', (TILE, TILE), (255, 255, 255, 0))
    tile.putalpha(ink)
    atlas.paste(tile, (index * TILE, 0))

atlas.save(OUTPUT)
print(f'Created {OUTPUT.relative_to(ROOT)} ({atlas.width}x{atlas.height})')
