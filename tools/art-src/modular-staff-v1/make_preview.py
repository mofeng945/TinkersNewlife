"""Build an editable Blockbench concept and render orthographic review views."""

import base64
import io
import json
import math
from pathlib import Path
import uuid

import numpy as np
from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parent
PALETTE = {
    "shaft": (65, 45, 53),
    "shaft_light": (105, 69, 66),
    "grip": (39, 58, 64),
    "gold": (173, 120, 58),
    "gold_light": (235, 190, 104),
    "gold_dark": (96, 64, 44),
    "crystal": (51, 184, 179),
    "crystal_light": (142, 239, 216),
    "inlay": (39, 111, 120),
}
PARTS = ["spell_core", "tough_binding", "tool_handle", "tough_handle"]
elements = []
groups = {part: [] for part in PARTS}


def cube(part, name, center, size, material, angle=0):
    center = np.array(center, dtype=float)
    size = np.array(size, dtype=float)
    ident = str(uuid.uuid5(uuid.NAMESPACE_URL, "tnl/staff-v1/" + name))
    tile = list(PALETTE).index(material)
    element = {
        "name": name,
        "from": (center - size / 2).tolist(),
        "to": (center + size / 2).tolist(),
        "origin": center.tolist(),
        "rotation": [0, 0, angle],
        "uuid": ident,
        "type": "cube",
        "box_uv": False,
        "faces": {
            face: {"uv": [tile * 8, 0, tile * 8 + 8, 8], "texture": 0}
            for face in ["north", "east", "south", "west", "up", "down"]
        },
    }
    elements.append(element)
    groups[part].append(ident)


def ring(part, name, y, width, height, material="gold"):
    cube(part, name, (0, y, 0), (width, height, width), material)


def build():
    ring("tough_handle", "lower_shaft", 8.4, 1.5, 13.6, "shaft")
    ring("tough_handle", "bottom_ferrule", 1.5, 2.2, 2.3)
    ring("tough_handle", "bottom_edge", .35, 1.6, .7, "gold_light")
    ring("tough_handle", "bottom_inlay", 2.9, 1.8, .5, "inlay")
    for side in [-1, 1]:
        cube("tough_handle", f"lower_fluting_{side}", (side * .76, 8.5, -.12), (.12, 9.2, .8), "shaft_light")
    ring("tough_handle", "lower_join", 15.5, 2.1, 1.1)
    ring("tool_handle", "upper_shaft", 23, 1.65, 14, "shaft")
    ring("tool_handle", "grip", 21.4, 2.05, 7.4, "grip")
    for i in range(7):
        ring("tool_handle", f"grip_wrap_{i}", 18.4 + i * .95, 2.17, .19, "shaft_light")
    for y in [17.4, 25.4]:
        ring("tool_handle", f"grip_cap_{y}", y, 2.35, .65)
    cube("tool_handle", "front_spine", (0, 28, -.88), (.46, 3.8, .15), "gold")
    cube("tool_handle", "rear_spine", (0, 28, .88), (.46, 3.8, .15), "gold_dark")
    ring("tough_binding", "neck_socket", 31.1, 2.65, 2.6)
    ring("tough_binding", "socket_lower_lip", 29.8, 3.1, .55, "gold_light")
    ring("tough_binding", "socket_upper_lip", 32.4, 3.25, .55, "gold_light")
    ring("tough_binding", "crown_stem", 34, 2.15, 2.7, "gold_dark")
    cube("tough_binding", "binding_front_seal", (0, 31.2, -1.51), (1.15, 1.15, .5), "crystal", 45)
    cube("tough_binding", "binding_back_seal", (0, 31.2, 1.48), (1.1, 1.7, .35), "gold_light")
    for side in [-1, 1]:
        # Paired supports enclose the central core while leaving its silhouette visible.
        cube("tough_binding", f"root_{side}", (side * 1.9, 35.5, 0), (1.15, 4.4, 2), "gold", -side * 45)
        cube("tough_binding", f"outer_riser_{side}", (side * 4.1, 38.5, 0), (1.05, 4.7, 1.8), "gold", -side * 22.5)
        cube("tough_binding", f"outer_riser_edge_{side}", (side * 4.1, 38.6, -1), (.35, 4, .23), "gold_light", -side * 22.5)
        cube("tough_binding", f"crown_shoulder_{side}", (side * 4.85, 41.3, 0), (1.3, 2, 2.25), "gold")
        cube("tough_binding", f"crown_hook_{side}", (side * 4.2, 43.1, 0), (.85, 2.8, 1.5), "gold", side * 22.5)
        cube("tough_binding", f"crown_tip_{side}", (side * 3.55, 44.8, 0), (.65, 1.25, 1.1), "gold_light", side * 22.5)
        cube("tough_binding", f"shoulder_gem_{side}", (side * 4.85, 41.3, -1.25), (.65, .8, .35), "inlay")
    ring("tough_binding", "core_pedestal", 36.8, 2.6, .8, "gold_light")
    for i, (y, width, height) in enumerate([(38, 1.4, 1.5), (39.5, 2.5, 1.5), (41.5, 3.4, 2.5), (43.5, 2.6, 1.5), (45, 1.65, 1.5), (46.2, .8, .9)]):
        cube("spell_core", f"crystal_tier_{i}", (0, y, 0), (width, height, width), "crystal")
    cube("spell_core", "core_highlight", (-.65, 41.5, -1.73), (.5, 2.3, .18), "crystal_light")
    cube("spell_core", "core_rear_inset", (0, 41.5, 1.73), (.65, 1.4, .15), "inlay")


def texture():
    atlas = Image.new("RGB", (len(PALETTE) * 8, 8))
    pixels = atlas.load()
    for tile, color in enumerate(PALETTE.values()):
        for y in range(8):
            for x in range(8):
                # Small coherent pixel clusters keep the palette readable at game scale.
                amount = [0, 5, -5, 2][((x // 2) + (y // 3) * 3 + tile) % 4]
                if x == 0:
                    amount += 8
                pixels[tile * 8 + x, y] = tuple(max(0, min(255, c + amount)) for c in color)
    atlas.save(ROOT / "preview-palette.png")
    return atlas


def export(atlas):
    encoded = io.BytesIO()
    atlas.save(encoded, format="PNG")
    model = {
        "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
        "name": "modular_staff_review_v1",
        "model_identifier": "modular_staff_review_v1",
        "visible_box": [1, 3, 0],
        "resolution": {"width": atlas.width, "height": atlas.height},
        "elements": elements,
        "outliner": [
            {"name": part, "origin": [0, 0, 0], "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, part)), "children": groups[part]}
            for part in PARTS
        ],
        "textures": [{
            "name": "preview-palette.png", "id": "0", "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "staff-palette")),
            "source": "data:image/png;base64," + base64.b64encode(encoded.getvalue()).decode(),
            "mode": "bitmap", "width": atlas.width, "height": atlas.height,
            "uv_width": atlas.width, "uv_height": atlas.height,
        }],
    }
    (ROOT / "modular-staff-v1.bbmodel").write_text(json.dumps(model, indent=2), encoding="utf8")


FACES = [([0, 1, 2, 3], [0, 0, -1]), ([4, 7, 6, 5], [0, 0, 1]),
         ([0, 4, 5, 1], [0, -1, 0]), ([3, 2, 6, 7], [0, 1, 0]),
         ([0, 3, 7, 4], [-1, 0, 0]), ([1, 5, 6, 2], [1, 0, 0])]


def render(model, atlas, yaw, pitch, width=480, height=1040):
    background = (236, 234, 227)
    rgb = np.empty((height, width, 3), dtype=np.uint8)
    rgb[:] = background
    depth = np.full((height, width), -np.inf)
    yaw, pitch = math.radians(yaw), math.radians(pitch)
    right = np.array([math.cos(yaw), 0, math.sin(yaw)])
    camera = np.array([math.sin(yaw) * math.cos(pitch), math.sin(pitch), -math.cos(yaw) * math.cos(pitch)])
    up = np.cross(right, camera)
    scale = 19.1
    tex = np.array(atlas)
    light = np.array([-.4, .8, -.6])
    light /= np.linalg.norm(light)
    for element in model:
        a, b = np.array(element["from"]), np.array(element["to"])
        vertices = np.array([[a[0], a[1], a[2]], [b[0], a[1], a[2]], [b[0], b[1], a[2]], [a[0], b[1], a[2]],
                             [a[0], a[1], b[2]], [b[0], a[1], b[2]], [b[0], b[1], b[2]], [a[0], b[1], b[2]]])
        angle = math.radians(element["rotation"][2])
        rotation = np.array([[math.cos(angle), -math.sin(angle), 0], [math.sin(angle), math.cos(angle), 0], [0, 0, 1]])
        rotation = np.asarray(element.get("preview_rotation_matrix", rotation))
        origin = np.array(element["origin"])
        vertices = (vertices - origin) @ rotation.T + origin
        centered = vertices - [0, 23.5, 0]
        screen = np.stack([width / 2 + centered @ right * scale, height / 2 - centered @ up * scale, centered @ camera], axis=1)
        uv = next(iter(element["faces"].values()))["uv"]
        uv_points = np.array([[uv[0], uv[3]], [uv[2], uv[3]], [uv[2], uv[1]], [uv[0], uv[1]]])
        for corners, normal in FACES:
            normal = rotation @ np.array(normal)
            if normal @ camera <= 0:
                continue
            shade = .7 + .3 * max(0, normal @ light)
            for indices in [(0, 1, 2), (0, 2, 3)]:
                triangle = screen[np.array(corners)[list(indices)]]
                triangle_uv = uv_points[list(indices)]
                xmin, ymin = np.maximum(0, np.floor(triangle[:, :2].min(axis=0)).astype(int))
                xmax, ymax = np.minimum([width - 1, height - 1], np.ceil(triangle[:, :2].max(axis=0)).astype(int))
                if xmin > xmax or ymin > ymax:
                    continue
                xx, yy = np.meshgrid(np.arange(xmin, xmax + 1) + .5, np.arange(ymin, ymax + 1) + .5)
                x0, y0 = triangle[0, :2]
                x1, y1 = triangle[1, :2]
                x2, y2 = triangle[2, :2]
                denominator = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
                if abs(denominator) < 1e-8:
                    continue
                w0 = ((y1 - y2) * (xx - x2) + (x2 - x1) * (yy - y2)) / denominator
                w1 = ((y2 - y0) * (xx - x2) + (x0 - x2) * (yy - y2)) / denominator
                w2 = 1 - w0 - w1
                zz = w0 * triangle[0, 2] + w1 * triangle[1, 2] + w2 * triangle[2, 2]
                region = depth[ymin:ymax + 1, xmin:xmax + 1]
                mask = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6) & (zz > region)
                uu = w0 * triangle_uv[0, 0] + w1 * triangle_uv[1, 0] + w2 * triangle_uv[2, 0]
                vv = w0 * triangle_uv[0, 1] + w1 * triangle_uv[1, 1] + w2 * triangle_uv[2, 1]
                samples = tex[np.clip(vv.astype(int), 0, 7), np.clip(uu.astype(int), int(uv[0]), int(uv[2]) - 1)]
                rgb[ymin:ymax + 1, xmin:xmax + 1][mask] = (samples[mask] * shade).astype(np.uint8)
                region[mask] = zz[mask]
    return Image.fromarray(rgb)


def sheet(atlas):
    board = Image.new("RGB", (2160, 1390), "#eceae3")
    draw = ImageDraw.Draw(board)
    title = ImageFont.truetype("C:/Windows/Fonts/msyhbd.ttc", 39)
    label = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 25)
    small = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 20)
    draw.text((64, 38), "模块化魔杖 · 手持立体造型首稿", font=title, fill="#283b40")
    draw.text((66, 101), "正交三视图与四分之三视角    /    同一模型、同一比例", font=small, fill="#606b6b")
    specs = [(0, 0, "正视"), (90, 0, "右侧"), (180, 0, "背视"), (32, 12, "立体视角")]
    for i, (yaw, pitch, name) in enumerate(specs):
        view = render(elements, atlas, yaw, pitch)
        x = 35 + i * 535
        board.paste(view, (x, 166))
        draw.text((x + 240, 1220), name, font=label, fill="#283b40", anchor="mm")
        if i < 3:
            draw.line((x + 510, 180, x + 510, 1200), fill="#d5d4cc", width=1)
    draw.line((65, 1280, 2095, 1280), fill="#b9c0b8", width=2)
    draw.text((65, 1303), "四部件    法术核心 / 绑定结与杖冠 / 上段握柄 / 下段杖身", font=small, fill="#465957")
    draw.text((65, 1344), "离线几何预览 · 中性底色与定向光 · 示意配色 · 待审查", font=small, fill="#67716c")
    board.save(ROOT / "modular-staff-v1-views.png")


if __name__ == "__main__":
    build()
    atlas = texture()
    export(atlas)
    # Reopen the saved source so that the preview validates exported geometry.
    saved = json.loads((ROOT / "modular-staff-v1.bbmodel").read_text(encoding="utf8"))
    elements = saved["elements"]
    assert sum(len(g["children"]) for g in saved["outliner"]) == len(elements)
    sheet(atlas)
    print(f"Rendered {len(elements)} cubes in four views from saved Blockbench source.")
