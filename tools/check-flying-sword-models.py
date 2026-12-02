"""Check the compact flying sword's parent chain, material slots and PNG resources.

Run with Python 3. Uses only the standard library.
"""

import json
from pathlib import Path
import struct

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'src/main/resources/assets'
PARTS = ('blade1', 'blade2', 'tough_handle1', 'tough_handle2', 'tool_handle')


def read_model(location):
    namespace, path = location.split(':', 1)
    return json.loads((ASSETS / namespace / 'models' / (path + '.json')).read_text(encoding='utf-8'))


def check_parent_chain(location):
    visited = set()
    while location:
        if location in visited:
            raise AssertionError(f'Model parent cycle at {location}')
        visited.add(location)
        # Vanilla's generated-item baking retains layer0..layer4 and drops named tool textures.
        if location in ('minecraft:item/handheld', 'minecraft:item/generated', 'minecraft:builtin/generated'):
            raise AssertionError(f'Generated-item parent discards tool material references: {location}')
        location = read_model(location).get('parent')


def main():
    for suffix in ('', '_broken'):
        location = 'tinkersnewlife:item/flying_sword_compact16' + suffix
        check_parent_chain(location)
        model = read_model(location)
        if model['loader'] != 'tconstruct:tool':
            raise AssertionError(f'{location}: expected material-aware tool loader')
        if model['parts'] != [{'name': name, 'index': index} for index, name in enumerate(PARTS)]:
            raise AssertionError(f'{location}: wrong material slot order')
        for name in PARTS:
            expected = 'tinkersnewlife:item/tool/flying_sword/compact16/' + name + suffix
            if model['textures'].get(name) != expected:
                raise AssertionError(f'{location}: invalid material texture {name}')

    source = ASSETS / 'tinkersnewlife/textures/item/tool/flying_sword'
    compact = source / 'compact16'
    for original in source.glob('*.png'):
        if not (compact / original.name).is_file():
            raise AssertionError(f'Missing compact material variant: {original.name}')
    images = list(compact.glob('*.png'))
    for image in images:
        header = image.read_bytes()[:24]
        if header[:8] != b'\x89PNG\r\n\x1a\n':
            raise AssertionError(f'Invalid PNG: {image.name}')
        width, height = struct.unpack('>II', header[16:24])
        if width != 16 or height < 16 or height % 16:
            raise AssertionError(f'{image.name}: invalid frame dimensions {width}x{height}')
        if height > 16 and not image.with_name(image.name + '.mcmeta').is_file():
            raise AssertionError(f'{image.name}: missing animation metadata')
    print(f'PASS two tool parent chains, ten material slots and {len(images)} 16px PNG resources')


if __name__ == '__main__':
    main()
