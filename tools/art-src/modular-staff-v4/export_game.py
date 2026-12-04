"""Export the saved Blockbench mesh and the four 16×16 inventory layers."""

import base64
import io
import json
from pathlib import Path
import struct

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent
ASSETS = ROOT.parents[2] / "src/main/resources/assets/tinkersnewlife"
PARTS = ("head", "binding", "handle1", "handle2")
GROUPS = ("spell_core", "tough_binding", "tool_handle", "tough_handle")
PASSES = ("solid", "rotor", "shell", "orbit")
ANIMATED = dict(zip(("crystal_core_rotor", "crystal_shell", "floating_ring"), PASSES[1:]))


def export():
    model = json.loads((ROOT / "modular-staff-v4.bbmodel").read_text(encoding="utf8"))
    source = model["textures"][0]["source"].split(",", 1)[1]
    atlas = Image.open(io.BytesIO(base64.b64decode(source))).convert("RGBA")
    assert atlas.size == (96, 8)
    elements = {element["uuid"]: element for element in model["elements"]}
    groups = {group["uuid"]: group for group in model["groups"]}
    batches = {}
    visited = set()

    def walk(node, slot=None, render_pass="solid"):
        if isinstance(node, str):
            element = elements[node]
            assert slot is not None and node not in visited
            visited.add(node)
            assert element["type"] == "mesh" and not any(element["rotation"])
            vertices = element["vertices"]
            target = batches.setdefault((slot, PASSES.index(render_pass)), [])
            for face in element["faces"].values():
                assert face["texture"] == 0
                corners = face["vertices"]
                for index in range(1, len(corners) - 1):
                    for key in (corners[0], corners[index], corners[index + 1]):
                        point = [a + b for a, b in zip(vertices[key], element["origin"])]
                        u, v = face["uv"][key]
                        target.extend((*point, u / atlas.width, v / atlas.height))
            return
        name = groups[node["uuid"]]["name"]
        if name in GROUPS:
            slot = GROUPS.index(name)
        for child in node["children"]:
            walk(child, slot, ANIMATED.get(name, render_pass))

    for node in model["outliner"]:
        walk(node)
    assert visited == elements.keys()
    directory = ASSETS / "item_meshes"
    directory.mkdir(exist_ok=True)
    with (directory / "modular_staff.mesh").open("wb") as out:
        out.write(struct.pack(">IB", 0x544E4C31, len(batches)))
        for (slot, render_pass), values in sorted(batches.items()):
            assert len(values) % 15 == 0
            out.write(struct.pack(">BBI", slot, render_pass, len(values) // 5))
            out.write(struct.pack(f">{len(values)}f", *values))
    directory = ASSETS / "textures/item/tool/modular_staff_mesh"
    directory.mkdir(exist_ok=True)
    for name in PARTS:
        atlas.save(directory / f"{name}.png")
    print(f"Exported {len(visited)} meshes in {len(batches)} batches")


def inventory():
    directory = ASSETS / "textures/item/tool/modular_staff_icon_v4"
    directory.mkdir(exist_ok=True)
    layers = {part: Image.new("RGBA", (16, 16)) for part in PARTS}

    def pixels(part, shade, points):
        for point in points:
            layers[part].putpixel(point, (shade, shade, shade, 255))

    pixels("handle2", 91, [(2, 14), (3, 14), (4, 13), (5, 12)])
    pixels("handle2", 174, [(2, 13), (3, 13), (4, 12)])
    pixels("handle2", 238, [(3, 13)])
    pixels("handle1", 101, [(5, 12), (6, 11), (7, 10), (8, 9)])
    pixels("handle1", 174, [(5, 11), (6, 10), (7, 9)])
    pixels("handle1", 238, [(5, 11), (7, 9)])
    # The crescent opens toward the upper right. The loop crosses the crystal below its tip.
    pixels("binding", 91, [(7, 8), (8, 8), (6, 7), (5, 6), (5, 5), (5, 4), (6, 3), (7, 2), (8, 1), (9, 1), (10, 1), (11, 2)])
    pixels("binding", 212, [(7, 7), (6, 6), (6, 5), (6, 4), (7, 3), (8, 2), (9, 1), (10, 2)])
    pixels("binding", 131, [(6, 6), (7, 5), (8, 5), (13, 3), (14, 3), (14, 4)])
    pixels("binding", 174, [(7, 7), (8, 8), (8, 9), (9, 8), (10, 8), (11, 7), (12, 7), (13, 6), (14, 5), (14, 4)])
    pixels("binding", 255, [(7, 3), (11, 7), (14, 4), (8, 9)])
    pixels("head", 101, [(12, 2), (11, 3), (10, 4), (9, 5), (8, 6), (8, 7), (9, 7), (10, 6), (11, 5), (12, 4)])
    pixels("head", 174, [(12, 3), (11, 4), (10, 5), (9, 6)])
    pixels("head", 255, [(11, 3), (10, 4), (10, 5)])
    for part in ("handle2", "handle1", "head", "binding"):
        image = layers[part]
        image.save(directory / f"{part}.png")
        broken = image.copy()
        if part in ("head", "binding"):
            draw = ImageDraw.Draw(broken)
            draw.rectangle((0, 0, 15, 3), fill=(0, 0, 0, 0))
            if part == "head":
                broken.putpixel((11, 4), (0, 0, 0, 0))
        broken.save(directory / f"{part}_broken.png")
    board = Image.new("RGB", (560, 340), "#221d2a")
    draw = ImageDraw.Draw(board)
    colored = Image.new("RGBA", (16, 16))
    tones = {"head": (253, 176, 249), "binding": (250, 204, 129),
             "handle1": (214, 170, 240), "handle2": (242, 227, 199)}
    for part in ("handle2", "handle1", "head", "binding"):
        sample = layers[part].copy()
        sample.putdata([(*(channel * value // 255 for channel in tones[part]), alpha)
                        for value, _, _, alpha in sample.getdata()])
        colored.alpha_composite(sample)
    large = colored.resize((256, 256), Image.Resampling.NEAREST)
    board.paste(large, (24, 24), large)
    for size, x, y in ((16, 358, 58), (32, 412, 50), (64, 472, 34)):
        draw.rectangle((x - 4, y - 4, x + size + 3, y + size + 3), fill="#453d4e", outline="#786981")
        icon = colored.resize((size, size), Image.Resampling.NEAREST)
        board.paste(icon, (x, y), icon)
        draw.text((x, 117), str(size), fill="#e9dcea")
    for index, part in enumerate(PARTS):
        icon = layers[part].resize((48, 48), Image.Resampling.NEAREST)
        x = 321 + 57 * index
        board.paste(icon, (x, 190), icon)
        draw.text((x, 246), part, fill="#e9dcea")
    draw.text((24, 302), "Example materials", fill="#e9dcea")
    draw.text((321, 302), "Grayscale generator layers", fill="#e9dcea")
    board.save(ROOT / "inventory-v4-preview.png")


if __name__ == "__main__":
    export()
    inventory()
