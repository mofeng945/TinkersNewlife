"""Create the elongated modular staff review model using the first draft renderer."""

import base64
import importlib.util
import io
import json
import math
from pathlib import Path
import sys
import uuid

import numpy as np
from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parent
sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location("staff_preview", ROOT.parent / "modular-staff-v1/make_preview.py")
preview = importlib.util.module_from_spec(spec)
spec.loader.exec_module(preview)
preview.ROOT = ROOT
preview.PALETTE = {
    "shaft": (218, 215, 199),
    "shaft_light": (244, 236, 213),
    "grip": (132, 117, 153),
    "gold": (183, 154, 106),
    "gold_light": (237, 218, 169),
    "gold_dark": (121, 97, 78),
    "crystal": (184, 140, 200),
    "crystal_light": (244, 202, 232),
    "inlay": (110, 86, 153),
}
cube = preview.cube
ring = preview.ring


def segment(part, name, start, end, width, depth, material):
    start, end = np.array(start, dtype=float), np.array(end, dtype=float)
    delta = end - start
    angle = math.degrees(math.atan2(-delta[0], delta[1]))
    cube(part, name, (start + end) / 2,
         (width, np.linalg.norm(delta[:2]) + .12, depth + abs(delta[2])), material, angle)


def build():
    ring("tough_handle", "long_lower_shaft", 12.9, 1.3, 22.8, "shaft")
    ring("tough_handle", "bottom_ferrule", 1.55, 1.9, 2.5)
    ring("tough_handle", "bottom_tip", .25, 1.2, .5, "gold_light")
    ring("tough_handle", "bottom_inlay", 3, 1.6, .5, "inlay")
    ring("tough_handle", "lower_join", 24.3, 1.85, .75)
    cube("tough_handle", "shaft_front_glint", (-.3, 13.5, -.69), (.2, 19.5, .1), "shaft_light")
    ring("tool_handle", "upper_shaft", 31.4, 1.45, 13.7, "shaft")
    ring("tool_handle", "grip", 30.6, 1.7, 6.9, "grip")
    for i in range(7):
        ring("tool_handle", f"grip_wrap_{i}", 27.8 + i * .92, 1.83, .13, "shaft_light")
    for y in [26.9, 34.4]:
        ring("tool_handle", f"grip_cap_{y}", y, 2, .5)
    cube("tool_handle", "upper_front_spine", (0, 36.5, -.78), (.35, 3.5, .12), "gold")
    ring("tough_binding", "neck_socket", 39.1, 2.25, 1.9)
    for y in [38, 40.2]:
        ring("tough_binding", f"socket_lip_{y}", y, 2.7, .4, "gold_light")
    cube("tough_binding", "front_binding_gem", (0, 39.1, -1.2), (.85, 1.15, .3), "crystal", 45)
    cube("tough_binding", "back_binding_seal", (0, 39.1, 1.2), (.7, 1.3, .3), "gold_light")
    ring("tough_binding", "crown_stem", 42.3, 1.65, 4.2, "shaft")
    for side in [-1, 1]:
        segment("tough_binding", f"petal_root_{side}", (0, 42, 0), (side * 2.1, 45.5, 0), .85, 1.4, "gold")
        segment("tough_binding", f"petal_blade_{side}", (side * 2.1, 45.5, 0), (side * 1.1, 49, 0), .7, 1.15, "shaft_light")
        segment("tough_binding", f"petal_inlay_{side}", (side * 1.8, 45.6, -.65), (side * 1.1, 48, -.65), .28, .2, "inlay")
    ring("tough_binding", "crystal_seat", 49, 1.8, .6, "gold_light")
    # The crescent is taller than it is wide and opens on the right.
    angles = np.linspace(math.radians(65), math.radians(290), 16)
    for i in range(len(angles) - 1):
        a, b = angles[i:i + 2]
        start = (4.55 * math.cos(a), 55.2 + 8.3 * math.sin(a), .3)
        end = (4.55 * math.cos(b), 55.2 + 8.3 * math.sin(b), .3)
        segment("tough_binding", f"crescent_{i}", start, end, .55, 1.2, "gold")
        inner_start = (4.05 * math.cos(a), 55.2 + 7.8 * math.sin(a), .3)
        inner_end = (4.05 * math.cos(b), 55.2 + 7.8 * math.sin(b), .3)
        segment("tough_binding", f"crescent_inner_{i}", inner_start, inner_end, .27, 1, "shaft_light")
    # A low diagonal arc crosses in front of the core and continues behind it.
    orbit = np.linspace(math.radians(-170), math.radians(165), 17)
    for i in range(len(orbit) - 1):
        a, b = orbit[i:i + 2]
        start = (5 * math.cos(a), 52.8 + 2 * math.cos(a) + .65 * math.sin(a), 2.1 * math.sin(a))
        end = (5 * math.cos(b), 52.8 + 2 * math.cos(b) + .65 * math.sin(b), 2.1 * math.sin(b))
        segment("tough_binding", f"orbital_band_{i}", start, end, .35, .45, "gold_light")
    for i, (y, width, height) in enumerate([
        (49.8, .8, 1.1), (51, 1.4, 1.3), (52.6, 2.1, 1.9),
        (55, 2.7, 2.9), (57.5, 2.15, 2.1), (59.3, 1.45, 1.5),
        (60.6, .8, 1.1), (61.45, .35, .6),
    ]):
        cube("spell_core", f"slender_core_{i}", (0, y, 0), (width, height, width * .8), "crystal")
    cube("spell_core", "core_front_glint", (-.55, 55, -1.11), (.35, 2.6, .14), "crystal_light")
    cube("spell_core", "core_back_inlay", (.4, 55, 1.11), (.3, 1.8, .14), "inlay")


def save_model(atlas):
    data = io.BytesIO()
    atlas.save(data, format="PNG")
    model = {
        "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
        "name": "modular_staff_review_v2",
        "model_identifier": "modular_staff_review_v2",
        "resolution": {"width": atlas.width, "height": atlas.height},
        "elements": preview.elements,
        "outliner": [{
            "name": name, "origin": [0, 0, 0],
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "v2/" + name)),
            "children": children,
        } for name, children in preview.groups.items()],
        "textures": [{
            "name": "preview-palette.png", "id": "0",
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "staff-v2-palette")),
            "source": "data:image/png;base64," + base64.b64encode(data.getvalue()).decode(),
            "mode": "bitmap", "width": atlas.width, "height": atlas.height,
            "uv_width": atlas.width, "uv_height": atlas.height,
        }],
    }
    path = ROOT / "modular-staff-v2.bbmodel"
    path.write_text(json.dumps(model, indent=2), encoding="utf8")
    saved = json.loads(path.read_text(encoding="utf8"))
    assert sum(len(g["children"]) for g in saved["outliner"]) == len(saved["elements"])
    return saved["elements"]


def make_sheet(model, atlas):
    board = Image.new("RGB", (2160, 1390), "#eceae3")
    draw = ImageDraw.Draw(board)
    title = ImageFont.truetype("C:/Windows/Fonts/msyhbd.ttc", 39)
    font = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 25)
    small = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 20)
    draw.text((64, 38), "模块化魔杖 · 修长杖身与月弧杖冠", font=title, fill="#3c354c")
    draw.text((66, 101), "第二稿    /    正交三视图与四分之三视角", font=small, fill="#706574")
    # Fit the taller model into the same review canvas while preserving all proportions.
    scale = 46.8 / 64
    fitted = []
    for element in model:
        element = dict(element)
        for key in ["from", "to", "origin"]:
            element[key] = (np.array(element[key]) * scale).tolist()
        fitted.append(element)
    views = [(0, 0, "正视"), (90, 0, "右侧"), (180, 0, "背视"), (32, 12, "立体视角")]
    for i, (yaw, pitch, name) in enumerate(views):
        x = 35 + i * 535
        board.paste(preview.render(fitted, atlas, yaw, pitch), (x, 166))
        draw.text((x + 240, 1220), name, font=font, fill="#3c354c", anchor="mm")
        if i < 3:
            draw.line((x + 510, 180, x + 510, 1200), fill="#d5d4cc")
    draw.line((65, 1280, 2095, 1280), fill="#c3b8c4", width=2)
    draw.text((65, 1303), "修长杖身 / 纵向晶核 / 月弧与斜环包围结构", font=small, fill="#65546b")
    draw.text((65, 1344), "离线几何预览 · 象牙白、香槟金与粉紫为示意配色 · 待审查", font=small, fill="#706574")
    board.save(ROOT / "modular-staff-v2-views.png")


if __name__ == "__main__":
    build()
    atlas = preview.texture()
    model = save_model(atlas)
    make_sheet(model, atlas)
    print(f"Rendered {len(model)} cubes in four views from saved v2 source.")
