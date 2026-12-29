from pathlib import Path
from sys import argv
from zipfile import ZipFile
from io import BytesIO

from PIL import Image, ImageOps


MASK = (
    '................',
    '........sss.....',
    '......ssssss....',
    '....ssssscccc...',
    '..sssssccccccc..',
    'ssssscccicccccc.',
    'ssscccciciccccc.',
    'scccccccicccccc.',
    'scppccccccccpppc',
    'ssppcccccccpppcc',
    '.ssppcccpppppccc',
    '..sspppppppccc..',
    '...sspppcccc....',
    '....sscccc......',
    '.....ssc........',
    '................',
)


def main():
    folder = Path(__file__).resolve().parent
    target = folder.parents[2] / 'src/main/resources/assets/tinkersnewlife/textures/item/tool/tinkers_spellbook/gilded'
    with ZipFile(argv[1]) as archive:
        source = archive.read('assets/irons_spellbooks/textures/item/gold_spell_book.png')
    sprite = Image.open(BytesIO(source)).convert('RGBA')
    assert sprite.size == (16, 16)
    base = ImageOps.grayscale(sprite).convert('RGBA')
    base.putalpha(sprite.getchannel('A'))
    base = Image.alpha_composite(Image.new('RGBA', base.size), base)
    for point, value in [((8, 5), 255), ((7, 6), 216), ((9, 6), 190), ((8, 7), 232)]:
        base.putpixel(point, (value, value, value, 255))
    names = dict(c='book_cover', p='book_pages', s='book_spine', i='inscription')
    layers = {key: Image.new('RGBA', base.size) for key in names}
    for row, line in enumerate(MASK):
        assert len(line) == 16
        for column, key in enumerate(line):
            pixel = base.getpixel((column, row))
            assert bool(pixel[3]) == (key != '.'), (column, row)
            if key != '.':
                layers[key].putpixel((column, row), pixel)
    merged = Image.new('RGBA', base.size)
    target.mkdir(parents=True, exist_ok=True)
    for key, layer in layers.items():
        merged.alpha_composite(layer)
        path = target / (names[key] + '.png')
        if path.exists():
            assert Image.open(path).tobytes() == layer.tobytes(), path
        else:
            layer.save(path)
    assert merged.tobytes() == base.tobytes()
    base.save(folder / 'gilded-base.png')
    preview = Image.new('RGBA', (640, 128), '#383440')
    for index, image in enumerate([base, *layers.values()]):
        preview.alpha_composite(image.resize((128, 128), Image.Resampling.NEAREST), (index * 128, 0))
    preview.save(folder / 'gilded-preview.png')


if __name__ == '__main__':
    main()
