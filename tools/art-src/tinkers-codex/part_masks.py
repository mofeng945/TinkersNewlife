from io import BytesIO
from pathlib import Path
import sys
from zipfile import ZipFile

from PIL import Image, ImageChops, ImageOps

from generate import PARTS, TEXTURES, material_catalog, tint


ROOT = Path(__file__).resolve().parent
OUTPUT = ROOT / 'overrides/assets/tinkersnewlife/textures'


def outline(mask):
    padded = ImageOps.expand(mask, 1)
    interior = mask.copy()
    for left, top in [(0, 1), (2, 1), (1, 0), (1, 2)]:
        neighbor = padded.crop((left, top, left + 16, top + 16))
        interior = ImageChops.darker(interior, neighbor)
    result = Image.new('RGBA', mask.size, '#817465')
    result.putalpha(ImageChops.subtract(mask, interior))
    return result


def save(image, path):
    target = OUTPUT / (path + '.png')
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


def generate(archive):
    blanks = {}
    for kind in ['cast', 'sand_cast', 'red_sand_cast']:
        data = archive.read(f'assets/tconstruct/textures/item/{kind}/blank.png')
        blanks[kind] = Image.open(BytesIO(data)).convert('RGBA')
    sheet = Image.new('RGBA', (100, 80), '#383440')
    parts = {}
    for row, name in enumerate(PARTS):
        part = Image.open(OUTPUT / f'item/tool/parts/{name}.png').convert('RGBA')
        parts[name] = part
        mask = part.getchannel('A')
        assert part.size == (16, 16) and set(mask.getdata()) == {0, 255}
        sheet.alpha_composite(part, (2, row * 20 + 2))
        for column, (kind, blank) in enumerate(blanks.items(), 1):
            cast = blank.copy()
            cast.paste((0, 0, 0, 0), (0, 0, 16, 16), mask)
            assert cast.getchannel('A').tobytes() == ImageOps.invert(mask).tobytes()
            save(cast, f'item/tool/cast/{name}_{kind}')
            sheet.alpha_composite(cast, (column * 20 + 2, row * 20 + 2))
        pattern = outline(mask)
        save(pattern, f'gui/tinker_pattern/{name}')
        sheet.alpha_composite(pattern, (82, row * 20 + 2))
    generated = set()
    for _, sprite, color, valid in material_catalog(archive):
        for name in valid:
            stem = name + '_' + sprite.replace(':', '_')
            generated.add(stem)
            save(tint(parts[name], color), 'item/tool/parts/' + stem)
    for name, part in parts.items():
        originals = TEXTURES / 'item/tool/parts'
        gray = Image.open(originals / (name + '.png')).convert('L')
        for legacy in originals.glob(name + '_*.png'):
            if legacy.stem in generated:
                continue
            pixels = Image.open(legacy).convert('RGBA')
            palette = {level: rgb[:3] for level, rgb in zip(gray.getdata(), pixels.getdata()) if rgb[3]}
            lookup = [palette[min(palette, key=lambda value: abs(value - level))] for level in range(256)]
            result = Image.new('RGBA', part.size)
            result.putdata([(*lookup[level], alpha) for level, alpha in part.convert('LA').getdata()])
            save(result, 'item/tool/parts/' + legacy.stem)
    sheet.resize((600, 480), Image.Resampling.NEAREST).save(ROOT / 'part-masks.png')


if __name__ == '__main__':
    with ZipFile(sys.argv[1]) as archive:
        generate(archive)
