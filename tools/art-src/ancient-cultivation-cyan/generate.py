import argparse
from pathlib import Path
from io import BytesIO
import math
import random
import zipfile
import xml.etree.ElementTree as ET

from PIL import Image, ImageDraw, ImageFilter, ImageChops

ROOT = Path(__file__).resolve().parents[3]
parser = argparse.ArgumentParser(description='Generate the cultivation fragment and editable OpenRaster sources.')
parser.add_argument('--output-dir', type=Path, default=ROOT / 'src/main/resources/assets/tinkersnewlife/textures/item')
OUT = parser.parse_args().output_dir
OUT.mkdir(parents=True, exist_ok=True)
HERE = Path(__file__).resolve().parent
W, H = 416, 610
random.seed(77134)


def rgba(size=(W, H)):
    return Image.new('RGBA', size, (0, 0, 0, 0))


def clip(layer, mask):
    layer.putalpha(ImageChops.multiply(layer.getchannel('A'), mask))
    return layer


def compose(layers):
    result = rgba(layers[0][1].size)
    for _, layer in layers:
        result = Image.alpha_composite(result, layer)
    return result


def save_ora(path, layers):
    size = layers[0][1].size
    root = ET.Element('image', {'w': str(size[0]), 'h': str(size[1]), 'name': path.stem, 'version': '0.0.3'})
    stack = ET.SubElement(root, 'stack')
    with zipfile.ZipFile(path, 'w') as archive:
        archive.writestr('mimetype', 'image/openraster', compress_type=zipfile.ZIP_STORED)
        for index, (name, layer) in enumerate(reversed(layers)):
            filename = f'data/layer{index}.png'
            ET.SubElement(stack, 'layer', {'name': name, 'src': filename, 'opacity': '1.0', 'visibility': 'visible', 'composite-op': 'svg:src-over', 'x': '0', 'y': '0'})
            buffer = BytesIO()
            layer.save(buffer, format='PNG')
            archive.writestr(filename, buffer.getvalue())
        archive.writestr('stack.xml', ET.tostring(root, encoding='utf-8', xml_declaration=True))
        buffer = BytesIO()
        compose(layers).save(buffer, format='PNG')
        archive.writestr('mergedimage.png', buffer.getvalue())


# The outline is shared, including the small burn-through holes.
mask = Image.new('L', (W, H), 0)
d = ImageDraw.Draw(mask)
d.polygon([(35,15),(82,17),(100,12),(153,16),(199,12),(244,16),(290,13),(333,18),(365,15),(375,24),(379,48),(376,75),(382,102),(378,131),(382,158),(378,183),(384,210),(378,232),(383,256),(380,286),(384,310),(378,339),(382,364),(378,390),(383,417),(379,443),(384,470),(377,496),(382,525),(377,546),(382,568),(372,575),(365,592),(346,586),(325,592),(306,585),(285,591),(261,585),(238,590),(213,584),(193,589),(171,583),(148,590),(124,584),(102,590),(81,582),(61,588),(49,580),(42,584),(31,573),(36,551),(30,526),(35,503),(31,477),(36,450),(30,428),(35,402),(31,376),(35,352),(30,326),(36,298),(31,272),(35,245),(30,221),(35,198),(31,172),(35,148),(30,121),(35,98),(31,72),(35,48),(29,31)], fill=255)
# Edge bites and irregular holes are kept outside the main text area.
for polygon in [[(28,74),(39,72),(45,78),(39,85),(29,86)], [(379,145),(369,148),(365,156),(373,163),(382,161)], [(28,308),(40,307),(45,313),(41,322),(30,324)], [(382,481),(370,481),(366,488),(370,496),(382,497)], [(87,582),(92,570),(98,567),(106,575),(106,590)], [(326,15),(329,26),(337,29),(344,20),(346,14)], [(51,125),(56,121),(61,124),(62,130),(57,134),(51,131)], [(354,530),(359,526),(365,529),(366,535),(361,539),(355,537)], [(61,554),(64,552),(68,554),(67,558),(63,559)]]:
    d.polygon(polygon, fill=0)

# Soft translucent pigments make a cloudy, aged blue-green paper.
base = rgba()
pixels = base.load()
coarse = Image.effect_noise((52, 77), 26).resize((W, H), Image.Resampling.BICUBIC).filter(ImageFilter.GaussianBlur(8))
mid = Image.effect_noise((W, H), 16).filter(ImageFilter.GaussianBlur(1.1))
cp, mp = coarse.load(), mid.load()
for y in range(H):
    for x in range(W):
        n = (cp[x,y]-128)*0.24 + (mp[x,y]-128)*0.17 + random.gauss(0, 1.8)
        pixels[x,y] = (int(max(0,min(255,174+n))), int(max(0,min(255,192+n))), int(max(0,min(255,181+n))), mask.getpixel((x,y)))

texture = rgba()
td = ImageDraw.Draw(texture)
for _ in range(4200):
    x, y = random.randrange(W), random.randrange(H)
    length = random.randrange(2, 16)
    color = random.choice([(226,231,209,25),(76,113,105,17),(240,238,216,19),(98,121,110,22)])
    td.line((x,y,x+random.randrange(-3,4),y+length), fill=color, width=1)
for _ in range(38):
    x, y = random.randrange(40, 370), random.randrange(25, 580)
    rx, ry = random.randrange(9, 36), random.randrange(5, 22)
    td.ellipse((x-rx,y-ry,x+rx,y+ry), outline=(102,129,116,12), width=random.randrange(1,3))
# Fold lines are subdued so dynamic text remains legible.
for points in [[(39,199),(139,196),(246,201),(375,197)],[(37,407),(130,404),(240,410),(378,405)],[(207,20),(204,150),(210,340),(205,584)]]:
    td.line(points, fill=(65,100,94,24), width=2)
    td.line([(x+2,y+2) for x,y in points], fill=(234,237,218,24), width=1)
texture = clip(texture, mask)

# Inside-edge rings, with stronger localized scorch around damaged sections.
edge = ImageChops.subtract(mask, mask.filter(ImageFilter.MinFilter(7)))
wide = ImageChops.subtract(mask, mask.filter(ImageFilter.MinFilter(23)))
scorch = rgba()
sd = ImageDraw.Draw(scorch)
for x,y,r in [(38,79,39),(373,155,41),(35,315,46),(375,490,44),(98,579,43),(337,21,33),(57,127,31),(360,533,31),(65,556,21),(368,579,35),(34,31,28)]:
    for radius in range(r, 0, -1):
        alpha = int(112 * (1-radius/r))
        sd.ellipse((x-radius,y-radius,x+radius,y+radius), fill=(161,113,55,alpha))
# Combine a gentle golden wash with darker rings at all broken edges.
scorch = clip(scorch.filter(ImageFilter.GaussianBlur(5)), mask)
ring = rgba()
ring.paste((163,125,76,45), (0,0,W,H), wide.point(lambda p: int(p*0.55)))
black_ring = rgba()
black_ring.paste((72,48,34,210), (0,0,W,H), edge.point(lambda p: int(p*0.72)))

ink = rgba()
idraw = ImageDraw.Draw(ink)
ink_dark = (42,57,53,190)
ink_faint = (56,72,65,130)
# Five separated pieces, laid out as an old exploded sword construction drawing.
# Paired broad blades converge on an implied central spine.
idraw.polygon([(207,159),(176,196),(169,244),(184,259),(200,237),(205,184)], fill=(48,65,60,128), outline=ink_dark, width=2)
idraw.polygon([(209,159),(238,196),(245,244),(230,259),(215,237),(211,184)], fill=(48,65,60,128), outline=ink_dark, width=2)
idraw.line([(207,163),(194,205),(184,251)], fill=(49,65,59,150), width=2)
idraw.line([(210,163),(223,205),(230,251)], fill=(49,65,59,150), width=2)
# Two rugged handle pieces flank the central tool handle.
for x in (165, 245):
    idraw.polygon([(x-6,261),(x+3,258),(x+9,264),(x+7,300),(x+2,308),(x-6,303)], fill=(48,64,59,145), outline=ink_dark)
    for y in range(269, 298, 7):
        idraw.line((x-5,y,x+7,y+5), fill=(180,191,172,120), width=2)
idraw.polygon([(202,259),(214,259),(217,269),(214,307),(208,319),(202,307),(199,269)], fill=(44,60,56,165), outline=ink_dark)
for y in range(275, 302, 6):
    idraw.line((201,y,214,y+4), fill=(180,190,174,120), width=1)
idraw.line([(181,263),(191,268),(197,267)], fill=ink_faint, width=1)
idraw.line([(219,267),(227,268),(236,263)], fill=ink_faint, width=1)
idraw.line([(159,254),(147,255),(140,260)], fill=ink_faint, width=1)
idraw.line([(257,254),(269,255),(276,260)], fill=ink_faint, width=1)
# Broken dry-brush strokes around the drawing, kept within the illustration band.
for _ in range(90):
    x, y = random.randrange(170,246), random.randrange(175,250)
    if random.random() < 0.65:
        idraw.line((x,y,x+random.randrange(-2,3),y+random.randrange(1,7)), fill=(31,48,44,random.randrange(8,34)), width=1)
ink = clip(ink, mask)

common = [('青灰纸底', base), ('纤维水渍与折痕', texture), ('局部烧黄', scorch), ('焦边晕染', ring), ('焦黑边缘', black_ring)]
front_layers = common + [('飞剑五部件墨绘', ink)]
back_layers = common

# Draw the icon deliberately at pixel scale for a clear 16-pixel silhouette.
icon_base = rgba((32,32))
a = ImageDraw.Draw(icon_base)
a.polygon([(7,3),(21,3),(26,8),(26,24),(24,27),(21,26),(19,28),(16,27),(13,28),(11,26),(8,27),(6,25),(7,21),(5,19),(6,16),(5,13),(6,10),(5,7)], fill=(69,57,40,255))
a.polygon([(8,4),(20,4),(25,9),(25,23),(23,26),(21,25),(19,27),(16,26),(13,27),(11,25),(8,26),(7,24),(8,21),(6,19),(7,16),(6,13),(7,10),(6,7)], fill=(145,139,102,255))
a.polygon([(8,5),(20,5),(24,9),(24,23),(22,25),(20,24),(18,26),(15,25),(13,26),(11,24),(8,25),(8,21),(7,19),(8,16),(7,13),(8,10),(7,7)], fill=(166,190,177,255))
a.polygon([(20,5),(20,10),(24,10)], fill=(105,139,128,255))
a.line([(20,5),(20,10),(24,10)], fill=(71,105,94,255), width=1)
a.line([(9,7),(16,7)], fill=(191,207,188,255))
a.line([(8,20),(10,20)], fill=(119,151,136,255))
a.point((22,22), fill=(204,203,171,255))
icon_ink = rgba((32,32))
i = ImageDraw.Draw(icon_ink)
i.polygon([(17,9),(20,12),(18,18),(16,20),(14,18),(15,12)], fill=(46,70,63,255))
i.line([(17,10),(17,18)], fill=(112,145,126,255))
i.line([(13,19),(20,19)], fill=(42,63,55,255), width=1)
i.line([(16,20),(16,23)], fill=(44,65,56,255), width=2)
i.point((15,24), fill=(44,65,56,255))
icon_layers = [('青纸焦边与折角', icon_base), ('剑形墨迹', icon_ink)]

outputs = [('ancient_cultivation_cyan_page.png', front_layers), ('ancient_cultivation_cyan_reverse.png', back_layers), ('ancient_cultivation_cyan_icon.png', icon_layers)]
for filename, layers in outputs:
    path = OUT / filename
    if path.exists():
        raise FileExistsError(f'Refusing to overwrite existing asset: {path}')
    compose(layers).save(path)
    save_ora(HERE / (path.stem + '.ora'), layers)

# Neutral background with original pages and native/nearest-neighbour icon previews.
sheet = Image.new('RGB', (1100, 660), (43,48,47))
for x, layers in [(15,front_layers),(446,back_layers)]:
    sheet.paste(compose(layers), (x,15), compose(layers))
icon = compose(icon_layers)
for x, y, size, source_size in [(900,30,32,32),(950,30,16,16),(890,110,192,32),(920,350,128,16)]:
    preview = icon.resize((source_size,source_size), Image.Resampling.NEAREST).resize((size,size), Image.Resampling.NEAREST)
    sheet.paste(preview, (x,y), preview)
sheet.save(HERE / 'contact-sheet.png')
