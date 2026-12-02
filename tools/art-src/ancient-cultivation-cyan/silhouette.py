"""Build the paper's ink silhouette from the artist's five aligned flying-sword layers."""
from io import BytesIO
from pathlib import Path
import hashlib
import json
import xml.etree.ElementTree as ET
import zipfile

from PIL import Image, ImageChops

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent
TEXTURES = ROOT / 'src/main/resources/assets/tinkersnewlife/textures/item'
PARTS = ('blade1', 'blade2', 'tough_handle1', 'tough_handle2', 'tool_handle')


def read_layers(path):
    with zipfile.ZipFile(path) as archive:
        stack = ET.fromstring(archive.read('stack.xml')).find('stack')
        return [(node.attrib['name'], Image.open(BytesIO(archive.read(node.attrib['src']))).convert('RGBA'))
                for node in reversed(list(stack))]


def compose(layers):
    result = Image.new('RGBA', layers[0][1].size)
    for _, layer in layers:
        result = Image.alpha_composite(result, layer)
    return result


def save_source(path, layers):
    size = layers[0][1].size
    metadata = ET.Element('image', {'w': str(size[0]), 'h': str(size[1]), 'name': path.stem, 'version': '0.0.3'})
    stack = ET.SubElement(metadata, 'stack')
    with zipfile.ZipFile(path, 'w', compression=zipfile.ZIP_DEFLATED) as archive:
        archive.writestr('mimetype', 'image/openraster', compress_type=zipfile.ZIP_STORED)
        for index, (name, layer) in enumerate(reversed(layers)):
            filename = f'data/layer{index}.png'
            ET.SubElement(stack, 'layer', {'name': name, 'src': filename, 'opacity': '1.0',
                          'visibility': 'visible', 'composite-op': 'svg:src-over', 'x': '0', 'y': '0'})
            buffer = BytesIO()
            layer.save(buffer, format='PNG')
            archive.writestr(filename, buffer.getvalue())
        archive.writestr('stack.xml', ET.tostring(metadata, encoding='utf-8', xml_declaration=True))
        buffer = BytesIO()
        compose(layers).save(buffer, format='PNG')
        archive.writestr('mergedimage.png', buffer.getvalue())


def ink_layer(mask, size, position, opacity):
    scaled = mask.resize(size, Image.Resampling.NEAREST)
    ink = Image.new('RGBA', size, (37, 58, 52, 0))
    ink.putalpha(scaled.point(lambda alpha: round(alpha * opacity / 255)))
    layer = Image.new('RGBA', (416, 610) if size[0] > 32 else (32, 32))
    layer.alpha_composite(ink, position)
    return layer


mask = Image.new('L', (32, 32))
source_hashes = {}
for name in PARTS:
    path = TEXTURES / 'tool/flying_sword' / (name + '.png')
    source = Image.open(path).convert('RGBA')
    assert source.size == mask.size
    mask = ImageChops.lighter(mask, source.getchannel('A'))
    source_hashes[path.relative_to(ROOT).as_posix()] = hashlib.sha256(path.read_bytes()).hexdigest()

page_layers = read_layers(HERE / 'ancient_cultivation_cyan_page.ora')[:-1]
page_layers.append(('用户飞剑原贴图轮廓·墨色剪影', ink_layer(mask, (192, 192), (112, 146), 187)))
icon_layers = read_layers(HERE / 'ancient_cultivation_cyan_icon.ora')[:1]
icon_layers.append(('用户飞剑原贴图轮廓·缩略剑影', ink_layer(mask, (18, 18), (7, 8), 230)))
outputs = [('ancient_cultivation_cyan_silhouette_page', page_layers),
           ('ancient_cultivation_cyan_silhouette_icon', icon_layers)]
for name, layers in outputs:
    path = TEXTURES / (name + '.png')
    if path.exists():
        raise FileExistsError(f'Choose a new export path for the next revision: {path}')
    compose(layers).save(path)
    save_source(HERE / (name + '.ora'), layers)

# Show original-scale paper and native/nearest-neighbour icon sizes on neutral grey.
sheet = Image.new('RGB', (820, 650), (43, 48, 47))
page = compose(page_layers)
sheet.paste(page, (15, 15), page)
icon = compose(icon_layers)
for position, native, enlarged in [((475, 35), 32, 32), ((540, 35), 16, 16),
                                     ((465, 120), 32, 224), ((485, 390), 16, 160)]:
    preview = icon.resize((native, native), Image.Resampling.NEAREST).resize((enlarged, enlarged), Image.Resampling.NEAREST)
    sheet.paste(preview, position, preview)
sheet.save(HERE / 'silhouette-preview.png')
(HERE / 'silhouette-sources.json').write_text(json.dumps(source_hashes, indent=2) + '\n', encoding='utf-8')
print('Generated page and icon from five original alpha layers, with editable OpenRaster sources.')
