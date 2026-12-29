from pathlib import Path
from PIL import Image, ImageDraw, ImageOps
import json
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[3] / 'src/main/resources'
TEXTURES = ROOT / 'assets/tinkersnewlife/textures'
PARTS = ['book_cover', 'book_pages', 'book_spine', 'inscription']


def save(image, path):
    target = TEXTURES / (path + '.png')
    target.parent.mkdir(parents=True, exist_ok=True)
    with target.open('xb') as stream:
        image.save(stream, 'PNG')


def tint(image, color):
    result = ImageOps.colorize(image.convert('L'), '#171322', '#fff8e4', mid=color, midpoint=160)
    result.putalpha(image.getchannel('A'))
    return result


def part(index):
    image = Image.new('RGBA', (16, 16))
    draw = ImageDraw.Draw(image)
    if index == 0:
        draw.polygon([(2, 3), (11, 1), (14, 3), (14, 12), (5, 15), (2, 13)], '#211d27')
        draw.polygon([(3, 4), (12, 2), (13, 3), (13, 11), (5, 13), (3, 12)], '#969696')
        draw.line([(4, 4), (12, 2), (13, 3)], '#efefef')
        draw.line([(4, 5), (4, 12), (12, 10)], '#515151')
        draw.line([(5, 6), (11, 4), (11, 9)], '#cfcfcf')
        draw.line([(6, 11), (12, 9)], '#707070')
        for left, top in [(3, 4), (11, 2), (12, 10), (4, 12)]:
            draw.rectangle((left, top, left + 1, top + 1), '#dddddd')
    if index == 1:
        for offset in [4, 2, 0]:
            draw.polygon([(1, 4+offset), (9, 1+offset), (14, 4+offset), (14, 6+offset), (6, 10+offset), (1, 7+offset)], '#28232c')
            draw.polygon([(2, 4+offset), (9, 2+offset), (13, 4+offset), (6, 8+offset)], '#eeeeee')
            draw.line([(2, 6+offset), (6, 9+offset), (13, 6+offset)], '#979797')
        for offset in range(3):
            draw.line([(5+offset, 4+offset), (9+offset, 3+offset)], '#828282')
    if index == 2:
        draw.polygon([(1, 11), (10, 1), (13, 1), (14, 4), (5, 14), (2, 14)], '#181523')
        draw.line([(3, 12), (12, 2)], '#bdbdbd', 3)
        draw.line([(3, 11), (11, 2)], '#f2f2f2')
        draw.line([(5, 13), (13, 4)], '#606060')
        for left, top in [(2, 10), (5, 7), (8, 4), (10, 2)]:
            draw.line([(left, top), (left+3, top+3)], '#464646', 2)
            draw.line([(left, top), (left+2, top+2)], '#ebebeb')
    if index == 3:
        draw.ellipse((2, 2, 13, 13), outline='#35313b', width=2)
        draw.ellipse((2, 2, 13, 13), outline='#b6b6b6')
        draw.polygon([(7, 0), (9, 5), (15, 7), (10, 9), (8, 15), (6, 10), (0, 8), (5, 6)], '#383440')
        draw.polygon([(7, 2), (9, 6), (13, 7), (9, 9), (8, 13), (6, 9), (2, 8), (6, 6)], '#cacaca')
        draw.rectangle((6, 6, 9, 9), '#686868')
        draw.rectangle((7, 7, 8, 8), '#ffffff')
    return image


def mold(mask, material):
    out = Image.new('RGBA', (16, 16))
    draw = ImageDraw.Draw(out)
    draw.rounded_rectangle((0, 0, 15, 15), 2, fill='#353535')
    draw.rounded_rectangle((1, 1, 14, 14), 1, fill='#9f9f9f')
    draw.line([(1, 12), (1, 2), (2, 1), (13, 1)], '#f8f8f8')
    draw.line([(2, 14), (14, 14), (14, 2)], '#616161')
    for col in range(2, 14):
        for row in range(2, 14):
            if (col * 7 + row * 19) % 11 == 0:
                draw.point((col, row), '#c6c6c6')
    cut = mask.resize((12, 12), Image.Resampling.NEAREST).getchannel('A')
    out.paste('#cccccc', (2, 3, 14, 15), cut)
    out.paste('#373737', (2, 2, 14, 14), cut)
    out.paste('#666666', (2, 2, 14, 14), ImageOps.invert(cut).point(lambda v: 0 if v else 55))
    return tint(out, material)


def book_layers():
    cover = Image.new('RGBA', (32, 32), '#777777')
    draw = ImageDraw.Draw(cover)
    for col in range(32):
        for row in range(32):
            if (col * 23 + row * 17 + (col ^ row)) % 13 < 3:
                draw.point((col, row), '#919191')
    for inset, color in [(0, '#363636'), (1, '#dddddd'), (2, '#535353'), (4, '#bcbcbc')]:
        draw.rectangle((inset, inset, 31-inset, 31-inset), outline=color)
    draw.polygon([(16, 4), (27, 16), (16, 27), (5, 16)], fill='#464646', outline='#bbbbbb')
    draw.ellipse((7, 7, 24, 24), outline='#8a8a8a')
    paper = Image.new('RGBA', (32, 32), '#efefef')
    draw = ImageDraw.Draw(paper)
    for row in [1, 5, 8, 10, 16, 20, 23, 26, 30]:
        draw.line((0, row, 31, row), '#b2b2b2')
        draw.line((row % 5, row, (row * 7) % 29 + 2, row), '#8b8b8b')
    spine = Image.new('RGBA', (16, 32), '#acacac')
    draw = ImageDraw.Draw(spine)
    for col, color in [(0, '#303030'), (1, '#777777'), (4, '#eeeeee'), (13, '#6c6c6c'), (15, '#262626')]:
        draw.line((col, 0, col, 31), color)
    for row in [1, 7, 22, 28]:
        draw.rectangle((0, row, 15, row+2), '#454545')
        draw.line((1, row, 14, row), '#ededed')
    star = part(3).resize((32, 32), Image.Resampling.NEAREST)
    trim = Image.new('RGBA', (16, 16), '#bb7632')
    draw = ImageDraw.Draw(trim)
    for inset, color in [(0, '#5e352a'), (1, '#fff2ad'), (3, '#dea344'), (6, '#fff6ce')]:
        draw.rectangle((inset, inset, 15-inset, 15-inset), fill=color)
    for image, name in zip([cover, paper, spine, star, trim], PARTS + ['trim']):
        save(image, 'item/tool/tinkers_codex/' + name)
    original = Image.open(TEXTURES / 'gui/tnl_codex/spread.png').convert('RGBA')
    masks = [Image.new('RGBA', original.size) for _ in PARTS]
    for col in range(original.width):
        for row in range(original.height):
            red, green, blue, alpha = original.getpixel((col, row))
            if not alpha: continue
            if abs(col-160) <= 6 or (166 <= col <= 173 and row >= 172): layer = 2
            elif min(col,319-col) < 9 or row < 10 or row > 202: layer = 0
            elif row in range(18,27) or row in range(183,192): layer = 3 if green < 157 else 1
            else: layer = 1
            pixel = (red,green,blue,alpha) if layer == 1 else (min(255,max(red,green,blue)*2),)*3+(alpha,)
            masks[layer].putpixel((col,row),pixel)
    for image,name in zip(masks, PARTS):save(image,'gui/tnl_codex/'+name)
    save(tint(part(3),'#bb81f2'),'gui/modifiers/binding')
    icons = [('appendix', 1, '#D8AD67'), ('focusing_seal', 3, '#BA81EA'), ('recall', 2, '#55CFDD'),
             ('shorthand', 0, '#F5CA63'), ('archive', 1, '#DDAD73'), ('ink_resonance', 3, '#CC8AF3'),
             ('rhythm', 2, '#69D7D5'), ('fluency', 0, '#EDCB86')]
    for name, index, color in icons:
        save(tint(part(index), color), 'gui/modifiers/' + name)


def inventory_icon():
    pixels = [
        '..........####..',
        '.......###YGg#..',
        '....###HHHhGG#..',
        '..##YGHhhcccd#..',
        '.#SYGhcdd*ccd#..',
        '.#Ssdcdd*+*cd#..',
        '.#Ssdc*+@W@+*#..',
        '.#Ssdccd*+*cd#..',
        '.#Ssdcccd*dcg#..',
        '.#YGdhccchhGY#..',
        '.#GgdchhhGG##p#.',
        '.#SsGYG###PPpp#.',
        '.#s#g##PPPpp##..',
        '..#pppppp###....',
        '...#gg###.......',
        '....##..........',
    ]
    palettes = [
        {'d': 76, 'c': 155, 'h': 202, 'H': 251},
        {'P': 254, 'p': 177},
        {'S': 242, 's': 129},
        {'*': 190, '+': 248, '@': 105},
        {'#': '#211624', 'Y': '#fff1ab', 'G': '#e7a643', 'g': '#985128', 'W': '#fffbd9'},
    ]
    for name, palette in zip(PARTS + ['trim'], palettes):
        image = Image.new('RGBA', (16, 16))
        draw = ImageDraw.Draw(image)
        for y, row in enumerate(pixels):
            assert len(row) == 16
            for x, key in enumerate(row):
                if key in palette:
                    color = palette[key]
                    draw.point((x, y), (color, color, color) if isinstance(color, int) else color)
        save(image, 'item/tool/tinkers_spellbook/gui/' + name)


def generate(archive):
    for index, name in enumerate(PARTS):
        image = part(index)
        save(image, 'item/tool/parts/' + name)
        save(tint(image, '#817465'), 'gui/tinker_pattern/' + name)
        for suffix, color in [('_cast', '#e8a01b'), ('_sand_cast', '#d7c28a'), ('_red_sand_cast', '#c36b37')]:
            save(mold(image, color), 'item/tool/cast/' + name + suffix)
    generate_materials(archive)
    book_layers()
    inventory_icon()


def material_catalog(archive):
    for path in sorted((ROOT / 'data').glob('*/tinkering/materials/stats/*.json')):
        stats = json.loads(path.read_text('utf-8-sig')).get('stats', {})
        valid = {part: stats['tinkersnewlife:' + part] for part in PARTS if 'tinkersnewlife:' + part in stats}
        if not valid:
            continue
        namespace = path.relative_to(ROOT / 'data').parts[0]
        material = namespace + ':' + path.stem
        folder = f'assets/{namespace}/tinkering/materials/'
        location = folder + path.name
        local = ROOT / location
        info = json.loads(local.read_text('utf-8-sig') if local.exists() else archive.read(location))
        sprite = info.get('texture', material)
        if 'parent' in info and 'color' not in info:
            info = json.loads(archive.read(folder + info['parent'].split(':')[1] + '.json'))
        color = '#' + info.get('color', 'FFF4F0E5')[-6:]
        yield material, sprite, color, valid
        if namespace == 'tconstruct':
            for entry in archive.namelist():
                if entry.startswith(folder + path.stem + '/') and entry.endswith('.json'):
                    variant = json.loads(archive.read(entry))
                    name = Path(entry).stem
                    texture = variant.get('texture', material + '_' + name)
                    if texture != sprite:
                        yield material + '#' + name, texture, '#' + variant.get('color', color)[-6:], valid


def generate_materials(archive):
    for material, sprite, color, valid in material_catalog(archive):
        for name in valid:
            path = 'item/tool/parts/' + name + '_' + sprite.replace(':', '_')
            if not (TEXTURES / (path + '.png')).exists():
                save(tint(part(PARTS.index(name)), color), path)


if __name__ == '__main__':
    with zipfile.ZipFile(sys.argv[1]) as archive:
        if '--materials-only' in sys.argv:
            generate_materials(archive)
        else:
            generate(archive)
