from pathlib import Path
import json
import sys
from generate import material_catalog
import zipfile
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageChops

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / 'src/main/resources/assets/tinkersnewlife'
OUT = ROOT / 'codex-review'
OUT.mkdir(exist_ok=True)
TIC = zipfile.ZipFile(sys.argv[1])
PARTS = ['book_cover','book_pages','book_spine','inscription']
NAMES = ['书封','书页','书脊','铭文']
MODEL = json.loads((ASSETS / 'models/item/tinkers_spellbook.json').read_text('utf8'))
LANG = json.loads(TIC.read('assets/tconstruct/lang/zh_cn.json'))
LANG.update(json.loads((ASSETS/'lang/zh_cn.json').read_text('utf8')))
CATALOG = list(material_catalog(TIC))
COLORS = {material: tuple(bytes.fromhex(color[1:])) for material, _, color, _ in CATALOG}


def texture(name):
    replacement = Path(__file__).parent / 'overrides/assets/tinkersnewlife/textures' / (name + '.png')
    if replacement.exists():
        return Image.open(replacement).convert('RGBA')
    return Image.open(ASSETS / 'textures' / (name + '.png')).convert('RGBA')


def label(material):
    if material in ('tconstruct:slimeskin', 'tconstruct:skyslimeskin','tconstruct:enderslimeskin'):
        return {'tconstruct:slimeskin':'大地黏液皮', 'tconstruct:skyslimeskin':'天空黏液皮',
                'tconstruct:enderslimeskin':'末影黏液皮'}[material]
    key = 'material.' + material.replace(':', '.').replace('#', '.')
    return LANG.get(key, '毒液' if material == 'tconstruct:venom' else material.split(':')[1])


def tint(source, color):
    return ImageChops.multiply(source, Image.new('RGBA',source.size,(*color,255)))


def text(image, xy, string, size=20, color='#e8dfc6', anchor='lm', bold=False):
    font = ImageFont.truetype('C:/Windows/Fonts/msyh' + ('bd' if bold else '') + '.ttc',size)
    ImageDraw.Draw(image).text(xy,string,font=font,fill=color,anchor=anchor)


def sheet(size, title, subtitle):
    image=Image.new('RGBA',size,'#151821')
    text(image,(48,54),title,36,'#f5d391',bold=True)
    text(image,(size[0]-46,54),subtitle,19,'#adc1d0','rm')
    ImageDraw.Draw(image).line((48,94,size[0]-48,94),'#735e47',2)
    return image


def place(image, sprite, center, size):
    image.alpha_composite(sprite.resize((size,size),0),(center[0]-size//2,center[1]-size//2))


def project(materials, size=260, angles=(18,-28,-12)):
    pitch,yaw,roll = np.radians(angles)
    def rotation(axis, theta):
        result=np.eye(3)
        a,b=(axis+1)%3,(axis+2)%3
        result[a,a]=result[b,b]=np.cos(theta)
        result[a,b]=-np.sin(theta)
        result[b,a]=np.sin(theta)
        return result
    matrix=rotation(0,pitch) @ rotation(1,yaw) @ rotation(2,roll)
    depth=np.full((size,size),-10000.)
    output=np.zeros((size,size,4),dtype=np.uint8)
    textures={}
    for key, location in MODEL['textures'].items():
        if key=='particle':continue
        source=texture(location.split(':')[1])
        if key in PARTS:source=tint(source,COLORS[materials[PARTS.index(key)]])
        textures[key]=np.asarray(source)
    for box in MODEL['elements']:
        lo=np.array(box['from'])-8;hi=np.array(box['to'])-8
        for face, params in box['faces'].items():
            axis,sign={'north':(2,-1),'south':(2,1),'up':(1,1),'down':(1,-1),'east':(0,1),'west':(0,-1)}[face]
            if sign*matrix[2,axis]<=0:continue
            row,col={2:(1,0),1:(2,0),0:(1,2)}[axis]
            origin=lo.copy();origin[axis]=hi[axis] if sign==1 else lo[axis];origin[row]=hi[row]
            right=np.zeros(3);right[col]=hi[col]-lo[col]
            down=np.zeros(3);down[row]=lo[row]-hi[row]
            screen=np.diag([size/21,-size/21,1]) @ matrix
            origin=screen@origin+np.array([size/2,size/2,0]);right=screen@right;down=screen@down
            corners=np.array([origin,origin+right,origin+down,origin+right+down]);x0,y0=np.maximum(0,np.floor(corners.min(0)[:2]).astype(int));x1,y1=np.minimum(size,np.ceil(corners.max(0)[:2]).astype(int))
            if x1<=x0 or y1<=y0:continue
            yy,xx=np.mgrid[y0:y1,x0:x1];inverse=np.linalg.inv(np.column_stack([right[:2],down[:2]]))
            u,v=(inverse@np.array([xx.ravel()+0.5-origin[0],yy.ravel()+0.5-origin[1]])).reshape(2,*xx.shape)
            z=origin[2]+u*right[2]+v*down[2]
            pixels=textures[params['texture'][1:]]
            if params.get('rotation')==90:pixels=np.rot90(pixels)
            rgba=pixels[np.clip((v*len(pixels)).astype(int),0,len(pixels)-1),np.clip((u*pixels.shape[1]).astype(int),0,pixels.shape[1]-1)].copy()
            rgba[:,:,:3]=(rgba[:,:,:3]*[.85,.94,1][axis]).astype('uint8')
            mask=(u>=0)&(u<1)&(v>=0)&(v<1)&(rgba[:,:,3]>0)&(z>depth[y0:y1,x0:x1]);depth[y0:y1,x0:x1][mask]=z[mask];output[y0:y1,x0:x1][mask]=rgba[mask]
    return Image.fromarray(output)


def opened(materials):
    spread=Image.new('RGBA',(320,224))
    for index,name in enumerate(PARTS):
        rgb=COLORS[materials[index]]
        if index==1:rgb=tuple(round(211.65+value*.17) for value in rgb)
        spread.alpha_composite(tint(texture('gui/tnl_codex/'+name),rgb))
    return spread


def inventory(materials):
    icon = Image.new('RGBA', (16, 16))
    for name, material in zip(PARTS, materials):
        icon.alpha_composite(tint(texture('item/tool/tinkers_spellbook/gilded/' + name), COLORS[material]))
    return icon


mix=['tinkersnewlife:dragon_scales','tconstruct:paper','tconstruct:rose_gold','tinkersnewlife:arcane_iron']
hero=sheet((1500,920),'匠造秘典   /   模型与界面','材料混搭    ·    离线模型预览')
for index,(title,view) in enumerate([('物品栏',(18,-28,-12)),('书脊与装订',(15,62,0)),('背面与展示框',(0,180,0))]):
    if index == 0:
        place(hero, inventory(mix), (175, 237), 224)
    else:
        hero.alpha_composite(project(mix, 260, view), (45 + index * 270, 110))
    text(hero, (175 + index * 270, 378), title, 19, anchor='mm')
for index,material in enumerate(mix):
    place(hero,texture('item/tool/parts/'+PARTS[index]+'_'+material.replace(':','_')),(948,150+index*65),52)
    text(hero,(998,150+index*65),NAMES[index],20,'#b2a0da');text(hero,(1110,150+index*65),label(material),23)
hero.alpha_composite(opened(mix).resize((640,448),0),(52,425))
if (ROOT/'codex-spell-preview.png').exists():
    sample=Image.open(ROOT/'codex-spell-preview.png').convert('RGBA').crop((315,48,1275,720)).resize((640,448),0)
    for left,top,right,bottom in [(60,29,100,70),(23,74,138,105),(22,110,135,181),(178,32,302,182)]:
        rect=(left*2,top*2,right*2,bottom*2);cut=sample.crop(rect);mask=cut.convert('L').point(lambda tone:255 if tone<145 else 0)
        if top==29:mask=Image.new('L',cut.size,255)
        hero.paste(cut,(52+rect[0],425+rect[1]),mask)
text(hero,(762,470),'工匠砧  ·  组装布局',25,'#f5d391',bold=True)
layout=json.loads((ROOT/'src/main/resources/data/tinkersnewlife/tinkering/station_layouts/tinkers_spellbook.json').read_text('utf8'))
for slot in layout['input_slots']:
    cx=760+slot['x']*4;cy=516+slot['y']*4
    ImageDraw.Draw(hero).rectangle((cx-38,cy-38,cx+38,cy+38),'#8b8b8b',outline='#d7d8d8',width=4)
    place(hero,texture('gui/tinker_pattern/'+slot['icon'].split(':')[1]),(cx,cy),64)
text(hero,(1095,658),'→',56,'#dab981','mm');hero.alpha_composite(project(mix,290,(-12,-35,14)),(1150,510))
text(hero,(765,831),'书封 × 2   ·   书页 × 2   ·   书脊 × 1   ·   铭文 × 1',22)
hero.convert('RGB').save(OUT/'codex.png')
parts=sheet((1260,740),'部件与铸模','四种部件    ·    十二只铸模    ·    工匠砧槽位图标')
for col,heading in enumerate(['灰度模板','金铸模','沙子铸模','红沙铸模','GUI 图标']):text(parts,(290+col*207,139),heading,20,'#aabdd2','mm')
for row,name in enumerate(PARTS):
    cy=226+row*138;text(parts,(57,cy),NAMES[row],25,bold=True)
    paths=['item/tool/parts/'+name]+['item/tool/cast/'+name+suffix for suffix in ['_cast','_sand_cast','_red_sand_cast']]+['gui/tinker_pattern/'+name]
    for col,path in enumerate(paths):place(parts,texture(path),(290+col*207,cy),112)
parts.convert('RGB').save(OUT/'casts.png')
def stat_label(name, stats):
    if name == 'book_cover':
        return f"法强 {stats['spell_power']:.0%}  ·  容量 ×{stats['slot_multiplier']:g}"
    if name == 'book_pages':
        return f"容量 {stats['spell_slots']}  ·  吟唱缩减 {stats['cast_time_reduction']:.0%}"
    if name == 'book_spine':
        return f"冷却缩减 {stats['cooldown_reduction']:.0%}  ·  法强 ×{stats['power_multiplier']:g}"
    return f"吟唱缩减 {stats['cast_time_reduction']:.0%}  ·  法强 {stats['spell_power']:.0%}"


for index, name in enumerate(PARTS):
    rows = [(m, sprite, valid[name]) for m, sprite, _, valid in CATALOG if name in valid]
    rows.sort(key=lambda row: (row[0].split(':')[0], row[0]))
    count = sum('#' not in row[0] for row in rows)
    gallery = sheet((1470, 150 + 106 * ((len(rows) + 2) // 3)), '匠造秘典   /   ' + NAMES[index],
                    f'{count} 种材料    ·    含配色变体共 {len(rows)} 款    ·    部件基础数值')
    for pos, (material, sprite, stats) in enumerate(rows):
        x = 38 + pos % 3 * 468
        y = 120 + pos // 3 * 106
        if pos // 3 % 2 == 0:
            ImageDraw.Draw(gallery).rectangle((x, y, x+458, y+102), '#202432')
        place(gallery, texture('item/tool/parts/' + name + '_' + sprite.replace(':', '_')), (x+56, y+51), 80)
        text(gallery, (x+113, y+33), label(material), 23, bold=True)
        text(gallery, (x+113, y+70), stat_label(name, stats), 19, '#afbed5')
    gallery.convert('RGB').save(OUT / f'materials-{index+1}.png')

examples = [
    ['tconstruct:leather', 'tconstruct:paper', 'tconstruct:wood', 'tconstruct:flint'],
    mix,
    ['tconstruct:enderslimeskin', 'tconstruct:paper', 'tconstruct:amethyst_bronze', 'tconstruct:ender_pearl'],
    ['tconstruct:blazewood', 'tinkersnewlife:arcane_cloth', 'tinkersnewlife:dragonsteel_fire', 'tconstruct:gold'],
]
icons = sheet((1040, 414), '匠造秘典   /   物品栏', '16 × 16    ·    离线分层换色预览')
for i, materials in enumerate(examples):
    x = 145 + i * 250
    image = inventory(materials)
    place(icons, image, (x, 223), 192)
    place(icons, image, (x, 345), 16)
    text(icons, (x, 380), label(materials[0]) + '书封', 20, anchor='mm')
icons.convert('RGB').save(OUT / 'inventory.png')
