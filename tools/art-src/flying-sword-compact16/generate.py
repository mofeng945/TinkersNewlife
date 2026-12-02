"""Export the editable 16px flying sword from normal.ora and broken.ora.

Requires Pillow. Pass --output-dir to re-export into a new (or empty) folder.
The five named raster layers are in TConstruct material-slot order (bottom to top).
Retain a shade from the corresponding old template when editing a layer.
The neighboring 32px game assets are read-only RGBA swatches, not geometry.
Supplemental material swatches are retained in supplemental-swatches.zip so a fresh
checkout can reproduce variants whose original swatches were local generated assets.
"""

import argparse
from collections import defaultdict
from io import BytesIO
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET
from zipfile import ZipFile

from PIL import Image, ImageDraw


HERE = Path(__file__).resolve().parent
SOURCE = HERE.parents[2] / 'src/main/resources/assets/tinkersnewlife/textures/item/tool/flying_sword'
PARTS = ('blade1', 'blade2', 'tough_handle1', 'tough_handle2', 'tool_handle')
STATES = (('normal', ''), ('broken', '_broken'))
SIZE = 16
OLD_SIZE = 32
CLEAR = (0, 0, 0, 0)


def rgba(source):
    with Image.open(source) as image:
        return image.convert('RGBA')


def read_ora(path):
    with ZipFile(path) as ora:
        root = ET.fromstring(ora.read('stack.xml'))
        stack = root.find('stack')
        if (root.get('w'), root.get('h')) != ('16', '16') or stack is None:
            raise ValueError(f'{path.name}: expected a 16x16 canvas with one stack')
        if [layer.get('name') for layer in stack] != list(reversed(PARTS)):
            raise ValueError(f'{path.name}: keep the five named layers in tool order')
        parts = {}
        for layer in stack:
            name = layer.get('name')
            if (layer.tag != 'layer' or layer.get('visibility', 'visible') != 'visible'
                    or float(layer.get('opacity', '1')) != 1
                    or layer.get('composite-op', 'svg:src-over') != 'svg:src-over'):
                raise ValueError(f'{path.name}/{name}: use a fully visible, normal raster layer')
            x, y = int(layer.get('x', '0')), int(layer.get('y', '0'))
            image = rgba(BytesIO(ora.read(layer.attrib['src'])))
            bounds = image.getbbox()
            if not bounds or not (0 <= x + bounds[0] < x + bounds[2] <= SIZE
                                  and 0 <= y + bounds[1] < y + bounds[3] <= SIZE):
                raise ValueError(f'{path.name}/{name}: missing pixels or pixels outside the canvas')
            canvas = Image.new('RGBA', (SIZE, SIZE))
            canvas.paste(image, (x, y))
            parts[name] = canvas
        return parts


def source_lookup(name, original, compact):
    """Record one 32px source coordinate for each drawn pixel, constrained by exact shade.

    Nearest *same-shade* coordinates keep spatial highlights rather than averaging them
    or taking one majority color per gray. The same sampling map is reused in every frame.
    """
    if original.size != (OLD_SIZE, OLD_SIZE):
        raise ValueError(f'{name}: original template is not 32x32')
    swatches = defaultdict(list)
    for i, pixel in enumerate(original.getdata()):
        if pixel[3]:
            swatches[pixel].append(i)
    lookup = []
    for i, pixel in enumerate(compact.getdata()):
        if not pixel[3]:
            lookup.append(None)
            continue
        if pixel not in swatches:
            raise ValueError(f'{name}: {pixel} at ({i % SIZE}, {i // SIZE}) is not an original shade')
        # Compare from the center of the corresponding 2x2 area; integer coordinates
        # are doubled so this also works with half-pixel centers.
        cx, cy = 4 * (i % SIZE) + 1, 4 * (i // SIZE) + 1
        lookup.append(min(swatches[pixel], key=lambda j: (
            (2 * (j % OLD_SIZE) - cx) ** 2 + (2 * (j // OLD_SIZE) - cy) ** 2, j)))
    return lookup


def metadata(path, frame_count):
    if not path.is_file():
        if frame_count != 1:
            raise ValueError(f'{path.name}: missing metadata for {frame_count} frames')
        return None
    data = path.read_bytes()
    description = json.loads(data)
    animation = description.get('animation')
    if animation is None:
        if frame_count != 1:
            raise ValueError(f'{path.name}: animated image lacks an animation section')
        return data
    if not isinstance(animation, dict) or type(animation.get('interpolate', False)) is not bool:
        raise ValueError(f'{path.name}: invalid animation section')
    changed = 'width' in animation or 'height' in animation
    if changed:
        width = animation.get('width', OLD_SIZE)
        height = animation.get('height', OLD_SIZE * frame_count)
        if width != OLD_SIZE or height != OLD_SIZE:
            raise ValueError(f'{path.name}: expected square {OLD_SIZE}px source frames')
        animation.update(width=SIZE, height=SIZE)
    frames = animation.get('frames', [])
    if not isinstance(frames, list):
        raise ValueError(f'{path.name}: invalid frame sequence')
    times = [animation.get('frametime', 1)]
    for frame in frames:
        if isinstance(frame, dict):
            times.append(frame.get('time', times[0]))
            frame = frame.get('index')
        if type(frame) is not int or not 0 <= frame < frame_count:
            raise ValueError(f'{path.name}: invalid frame index {frame!r}')
    if any(type(t) is not int or t < 1 for t in times):
        raise ValueError(f'{path.name}: invalid frame duration')
    if changed:
        return (json.dumps(description, indent=2, ensure_ascii=False) + '\n').encode('utf-8')
    return data


def visible_pixels(pixels):
    # Ignore RGB values under full transparency when checking animation changes.
    return tuple(p if p[3] else CLEAR for p in pixels)


def recolor(path, original, lookup, source_data=None):
    image = rgba(BytesIO(source_data) if source_data is not None else path)
    if image.width != OLD_SIZE or not image.height or image.height % OLD_SIZE:
        raise ValueError(f'{path.name}: expected vertically stacked 32x32 frames, got {image.size}')
    frame_count = image.height // OLD_SIZE
    meta = metadata(path.with_name(path.name + '.mcmeta'), frame_count)
    grayscale = tuple(original.getdata())
    result = Image.new('RGBA', (SIZE, SIZE * frame_count))
    distinct_frames = {}
    ambiguous = False
    for frame in range(frame_count):
        y = frame * OLD_SIZE
        pixels = tuple(image.crop((0, y, OLD_SIZE, y + OLD_SIZE)).getdata())
        palette = defaultdict(set)
        for gray, pixel in zip(grayscale, pixels):
            if gray[3]:
                palette[gray].add(pixel)
            elif pixel[3]:
                raise ValueError(f'{path.name}: frame {frame} has pixels outside its template mask')
        ambiguous |= any(len(colors) > 1 for colors in palette.values())
        sampled = tuple(pixels[i] if i is not None else CLEAR for i in lookup)
        src_alpha = {p[3] for colors in palette.values() for p in colors}
        dst_alpha = {sampled[j][3] for j, i in enumerate(lookup) if i is not None}
        if any(0 < a < 255 for a in src_alpha) and not any(0 < a < 255 for a in dst_alpha):
            raise ValueError(f'{path.name}: frame {frame} lost all semitransparent samples')
        if 0 in src_alpha and 0 not in dst_alpha:
            raise ValueError(f'{path.name}: frame {frame} lost all stencil cutouts')
        if not any(dst_alpha):
            raise ValueError(f'{path.name}: frame {frame} lost all visible samples')
        raster = Image.new('RGBA', (SIZE, SIZE))
        raster.putdata(sampled)
        result.paste(raster, (0, frame * SIZE))
        before, after = visible_pixels(pixels), visible_pixels(sampled)
        if distinct_frames.setdefault(after, before) != before:
            raise ValueError(f'{path.name}: distinct source frames collapsed into one')
    return result, meta, frame_count, ambiguous


def composite(images, frame=0):
    merged = Image.new('RGBA', (SIZE, SIZE))
    for image in images:
        y = (frame if image.height > SIZE else 0) * SIZE
        merged = Image.alpha_composite(merged, image.crop((0, y, SIZE, y + SIZE)))
    return merged


def make_preview(images):
    iron, cobalt, wood, fiery = ('tconstruct_' + m for m in ('iron', 'cobalt', 'wood', 'fiery'))
    dreadsteel, gheloth = ('tinkersnewlife_' + m for m in ('dreadsteel', 'gheloth_remains'))
    examples = (
        ('Grayscale', (), 0), ('Iron / wood', (iron,) * 4 + (wood,), 0),
        ('Cobalt / wood', (cobalt,) * 4 + (wood,), 0), ('Wood', (wood,) * 5, 0),
        ('Dreadsteel', (dreadsteel,) * 5, 0), ('Gheloth', (gheloth,) * 5, 0),
        ('Fiery / frame 0', (fiery,) * 5, 0), ('Fiery / frame 1', (fiery,) * 5, 1),
    )
    width = 120
    preview = Image.new('RGB', (width * len(examples) + 16, 476), '#171b22')
    draw = ImageDraw.Draw(preview)
    draw.text((14, 9), 'FLYING SWORD / COMPACT 16', fill='#edf0f4', font_size=15)
    draw.text((14, 29), 'Offline pixel preview: 1x on light tiles; 6x nearest-neighbor on dark tiles',
              fill='#b5c0cd')

    def tile(sprite, x, y, scale, bg):
        sprite = sprite.resize((SIZE * scale, SIZE * scale), Image.Resampling.NEAREST)
        draw.rectangle((x, y, x + sprite.width - 1, y + sprite.height - 1), fill=bg)
        preview.paste(sprite, (x, y), sprite)

    for row, (label, suffix) in enumerate(STATES):
        top = 50 + row * 160
        draw.text((14, top), label.upper(), fill='#edf0f4')
        for col, (label, materials, frame) in enumerate(examples):
            keys = (part + suffix for part in PARTS)
            if materials:
                keys = (f'{part}{suffix}_{mat}' for part, mat in zip(PARTS, materials))
            sprite = composite((images[key + '.png'] for key in keys), frame)
            x = 14 + col * width
            draw.text((x + 21, top + 22), label, fill='#d4dce6')
            tile(sprite, x, top + 19, 1, '#c6c7ca')
            tile(sprite, x, top + 42, 6, '#353c47')
    draw.line((14, 362, preview.width - 16, 362), fill='#394454')
    draw.text((14, 374), 'MATERIAL SLOTS  /  NORMAL LEFT, BROKEN RIGHT', fill='#edf0f4')
    for i, part in enumerate(PARTS):
        x = 14 + i * 192
        draw.text((x, 396), f'{i}  {part}', fill='#d4dce6')
        for col, (_, suffix) in enumerate(STATES):
            tile(images[part + suffix + '.png'], x + col * 54, 415, 3, '#353c47')
    return preview


def build():
    original, lookup, images, sidecars = {}, {}, {}, {}
    for state, suffix in STATES:
        layers = read_ora(HERE / (state + '.ora'))
        for part in PARTS:
            stem = part + suffix
            key = stem + '.png'
            original[stem] = rgba(SOURCE / key)
            images[key] = layers[part]
            lookup[stem] = source_lookup(key, original[stem], images[key])

    variant_counts = dict.fromkeys(original, 0)
    ambiguous = []
    animated = 0
    source_sidecars = {p.name for p in SOURCE.glob('*.png.mcmeta')}
    names = '|'.join(map(re.escape, sorted(original, key=len, reverse=True)))
    variant = re.compile(rf'({names})_[a-z0-9]+_[a-z0-9_]+')
    sources = {path.name: None for path in SOURCE.glob('*.png')}
    with ZipFile(HERE / 'supplemental-swatches.zip') as swatches:
        for name in swatches.namelist():
            if Path(name).name != name or not name.endswith('.png'):
                raise ValueError(f'Unexpected supplemental swatch: {name}')
            sources.setdefault(name, swatches.read(name))
    for name in sorted(sources):
        path = SOURCE / name
        if path.stem in original:
            continue
        match = variant.fullmatch(path.stem)
        if not match:
            raise ValueError(f'{path.name}: does not match any flying sword material layer')
        stem = match[1]
        image, meta, count, spatial = recolor(path, original[stem], lookup[stem], sources[name])
        images[path.name] = image
        variant_counts[stem] += 1
        animated += count > 1
        if spatial:
            ambiguous.append(path.name)
        if meta is not None:
            sidecars[path.name + '.mcmeta'] = meta
    if source_sidecars != sidecars.keys():
        raise ValueError(f'Unmatched source metadata: {sorted(source_sidecars - sidecars.keys())}')
    return images, sidecars, variant_counts, animated, ambiguous


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output-dir', type=Path, default=SOURCE / 'compact16')
    parser.add_argument('--preview', type=Path, help='optionally write a new preview PNG')
    args = parser.parse_args()
    try:
        out = args.output_dir.resolve()
        preview = args.preview.resolve() if args.preview else None
        if out.exists() and (not out.is_dir() or next(out.iterdir(), None) is not None):
            raise ValueError(f'Output already exists and is not an empty directory: {out}')
        if preview and (preview.exists() or preview == out or out in preview.parents):
            raise ValueError(f'Preview must be a new file outside the texture directory: {preview}')
        images, sidecars, counts, animated, ambiguous = build()
        sheet = make_preview(images) if preview else None
        out.mkdir(parents=True, exist_ok=True)
        for name, image in images.items():
            with (out / name).open('xb') as dest:
                image.save(dest, format='PNG')
        for name, data in sidecars.items():
            with (out / name).open('xb') as dest:
                dest.write(data)
        if preview:
            preview.parent.mkdir(parents=True, exist_ok=True)
            with preview.open('xb') as dest:
                sheet.save(dest, format='PNG')
    except (OSError, ValueError) as error:
        parser.exit(1, f'{error}\n')
    print(f'{len(counts)} templates, {sum(counts.values())} variants ({animated} animated), '
          f'{len(sidecars)} metadata files; output: {out}')
    for part, count in counts.items():
        print(f'  {part}: {count} variants')
    print(f'{len(ambiguous)} nonuniform shade maps; resolved by position within the same shade.')


if __name__ == '__main__':
    main()
