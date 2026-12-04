"""Detailed crescent and independently animated floating ring review model."""

import base64
import copy
import importlib.util
import io
import json
import math
from pathlib import Path
import sys
import uuid

import numpy as np
from PIL import Image, ImageDraw, ImageFont


sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("staff_v2", ROOT.parent / "modular-staff-v2/make_preview.py")
v2 = importlib.util.module_from_spec(spec)
spec.loader.exec_module(v2)
preview = v2.preview
preview.ROOT = ROOT
cube = preview.cube
PIVOT = np.array([0, 54, 0], dtype=float)
RING_GROUP = "floating_ring"
MOUNT_ID = str(uuid.uuid5(uuid.NAMESPACE_URL, "staff-v3/orbit-mount"))
ROTOR_ID = str(uuid.uuid5(uuid.NAMESPACE_URL, "staff-v3/orbit-rotor"))


def build():
    v2.build()
    removed = {e["uuid"] for e in preview.elements if e["name"].startswith("orbital_band_")}
    preview.elements[:] = [e for e in preview.elements if e["uuid"] not in removed]
    preview.groups["tough_binding"] = [i for i in preview.groups["tough_binding"] if i not in removed]
    preview.groups[RING_GROUP] = []
    for i, degrees in enumerate([98, 141, 184, 227, 269]):
        a = math.radians(degrees)
        x, y = 4.55 * math.cos(a), 55.2 + 8.3 * math.sin(a)
        angle = math.degrees(math.atan2(4.55 * math.sin(a), 8.3 * math.cos(a)))
        for face in [-1, 1]:
            z = .3 + face * .77
            cube("tough_binding", f"crescent_gem_bezel_{i}_{face}", (x, y, z), (1.08, 1.3, .4), "gold_light", angle)
            cube("tough_binding", f"crescent_gem_{i}_{face}", (x, y, z + face * .22), (.62, .85, .25),
                 "crystal" if i % 2 == 0 else "inlay", angle)
    for i, degrees in enumerate([117, 162, 205, 248]):
        a = math.radians(degrees)
        x, y = 4.55 * math.cos(a), 55.2 + 8.3 * math.sin(a)
        angle = math.degrees(math.atan2(4.55 * math.sin(a), 8.3 * math.cos(a)))
        for offset in [-.22, .22]:
            cube("tough_binding", f"crescent_engraving_{i}_{offset}", (x, y + offset, -.35), (.42, .1, .12), "gold_dark", angle)
    # Geometry is authored in a horizontal local plane. The mount tilts the entire assembly.
    radius = 4.65
    for i in range(32):
        a, b = i * math.tau / 32, (i + 1) * math.tau / 32
        x, z = radius * math.cos((a + b) / 2), radius * math.sin((a + b) / 2)
        chord = 2 * radius * math.sin(math.pi / 32)
        cube(RING_GROUP, f"ring_band_{i}", (x, 54, z), (chord + .1, .38, .48), "gold")
        element = preview.elements[-1]
        # A tangent-aligned cuboid is stored as a Y rotation in Blockbench.
        element["rotation"] = [0, -math.degrees((a + b) / 2) - 90, 0]
        if i % 2 == 0:
            cube(RING_GROUP, f"ring_engraved_panel_{i}", (x, 54.23, z), (.43, .12, .34),
                 "inlay" if i % 8 == 0 else "gold_dark")
    # Unequal stones and spacing make angular movement visible from the player's view.
    for i, (degrees, size, material) in enumerate([(12, 1.1, "crystal"), (143, .72, "inlay"), (258, .85, "crystal_light")]):
        a = math.radians(degrees)
        x, z = radius * math.cos(a), radius * math.sin(a)
        cube(RING_GROUP, f"ring_gem_mount_{i}", (x, 54.25, z), (size + .3, .45, size + .3), "gold_light")
        cube(RING_GROUP, f"ring_gem_{i}", (x, 54.65, z), (size, .5, size), material)
        cube(RING_GROUP, f"ring_gem_underside_{i}", (x, 53.68, z), (size * .65, .35, size * .65), material)
    for i, degrees in enumerate([36, 48, 171, 183]):
        a = math.radians(degrees)
        cube(RING_GROUP, f"ring_pearl_{i}", (radius * math.cos(a), 54.38, radius * math.sin(a)), (.28, .3, .28), "shaft_light")


def rotation_x(angle):
    c, s = math.cos(angle), math.sin(angle)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def rotation_y(angle):
    c, s = math.cos(angle), math.sin(angle)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rotation_z(angle):
    c, s = math.cos(angle), math.sin(angle)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def frame_model(model, phase):
    result = []
    tilt = rotation_z(math.radians(-20))
    orbit = tilt @ rotation_y(phase * math.tau)
    bob_phase = (phase * 2) % 1
    floating = np.array([0, np.interp(bob_phase, [0, .25, .5, .75, 1], [0, .45, 0, -.45, 0]), 0])
    for source in model:
        element = copy.deepcopy(source)
        rx, ry, rz = np.radians(source["rotation"])
        local = rotation_z(rz) @ rotation_y(ry) @ rotation_x(rx)
        if source["uuid"] in RING_IDS:
            origin = np.array(source["origin"])
            center = PIVOT + orbit @ (origin - PIVOT) + floating
            offset = center - origin
            for key in ["from", "to", "origin"]:
                element[key] = (np.array(source[key]) + offset).tolist()
            local = orbit @ local
        element["preview_rotation_matrix"] = local.tolist()
        result.append(element)
    return result


def keyframe(channel, time, values):
    return {"channel": channel, "time": time, "interpolation": "linear",
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"staff-v3/{channel}/{time}/{values}")),
            "data_points": [dict(zip(["x", "y", "z"], map(str, values)))]}


def save_model(atlas):
    buf = io.BytesIO()
    atlas.save(buf, format="PNG")
    outliner = []
    for part in preview.PARTS:
        children = list(preview.groups[part])
        if part == "tough_binding":
            children.append({"name": "orbit_mount", "uuid": MOUNT_ID, "origin": PIVOT.tolist(),
                             "rotation": [0, 0, -20], "children": [
                                 {"name": "floating_ring", "uuid": ROTOR_ID, "origin": PIVOT.tolist(),
                                  "rotation": [0, 0, 0], "children": list(RING_IDS)}]})
        outliner.append({"name": part, "origin": [0, 0, 0],
                         "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "v3/" + part)), "children": children})
    model = {
        "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
        "name": "modular_staff_review_v3", "model_identifier": "modular_staff_review_v3",
        "resolution": {"width": atlas.width, "height": atlas.height},
        "elements": preview.elements, "outliner": outliner,
        "textures": [{"name": "preview-palette.png", "id": "0", "mode": "bitmap",
                      "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "staff-v3-palette")),
                      "width": atlas.width, "height": atlas.height,
                      "uv_width": atlas.width, "uv_height": atlas.height,
                      "source": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()}],
        "animations": [{"uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "staff-v3/animation")),
                        "name": "animation.modular_staff.ring_idle", "loop": "loop", "length": 4.8,
                        "animators": {
                            ROTOR_ID: {"name": "floating_ring", "type": "bone", "keyframes": [
                                keyframe("rotation", t, [0, y, 0]) for t, y in [(0, 0), (1.2, 90), (2.4, 180), (3.6, 270), (4.8, 360)]]},
                            MOUNT_ID: {"name": "orbit_mount", "type": "bone", "keyframes": [
                                keyframe("position", t, [0, y, 0]) for t, y in [
                                    (0, 0), (.6, .45), (1.2, 0), (1.8, -.45), (2.4, 0),
                                    (3, .45), (3.6, 0), (4.2, -.45), (4.8, 0)]]},
                        }}],
    }
    path = ROOT / "modular-staff-v3.bbmodel"
    path.write_text(json.dumps(model, indent=2), encoding="utf8")
    saved = json.loads(path.read_text(encoding="utf8"))
    references = []

    def collect(groups):
        for group in groups:
            if isinstance(group, str):
                references.append(group)
            else:
                collect(group["children"])

    collect(saved["outliner"])
    assert len(references) == len(set(references)) == len(saved["elements"])
    assert set(references) == {e["uuid"] for e in saved["elements"]}
    return saved["elements"]


def detail_view(model, atlas, phase, yaw=25, pitch=12):
    fitted = frame_model(model, phase)
    # The existing renderer centers on Y=23.5. Translate the head to this center.
    for element in fitted:
        for key in ["from", "to", "origin"]:
            point = np.array(element[key])
            point[1] -= 31.7
            element[key] = point.tolist()
    return preview.render(fitted, atlas, yaw, pitch, width=720, height=570)


def render_outputs(model, atlas):
    v2.ROOT = ROOT
    v2.make_sheet(frame_model(model, 0), atlas)
    (ROOT / "modular-staff-v2-views.png").replace(ROOT / "modular-staff-v3-views.png")
    # Replace the inherited sheet caption with the current review version.
    sheet = Image.open(ROOT / "modular-staff-v3-views.png").convert("RGB")
    draw = ImageDraw.Draw(sheet)
    draw.rectangle((60, 28, 2110, 135), fill="#eceae3")
    title = ImageFont.truetype("C:/Windows/Fonts/msyhbd.ttc", 39)
    text = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 22)
    draw.text((64, 38), "模块化魔杖 · 镶嵌月弧与浮动圆环", font=title, fill="#3c354c")
    draw.text((66, 101), "第三稿    /    正视、右侧、背视与立体视角", font=text, fill="#706574")
    sheet.save(ROOT / "modular-staff-v3-views.png")
    frames = [detail_view(model, atlas, i / 48) for i in range(48)]
    frames[0].save(ROOT / "ring-floating-preview.gif", save_all=True, append_images=frames[1:], duration=100, loop=0, disposal=2)
    board = Image.new("RGB", (1440, 1260), "#eceae3")
    draw = ImageDraw.Draw(board)
    for i, phase in enumerate([0, .25, .5, .75]):
        x, y = i % 2 * 720, i // 2 * 630
        board.paste(frames[i * 12], (x, y + 45))
        draw.text((x + 36, y + 14), f"圆环转角 {i * 90}°", font=text, fill="#55465e")
    board.save(ROOT / "ring-details-phases.png")
    gif = Image.open(ROOT / "ring-floating-preview.gif")
    assert gif.n_frames == 48
    print(f"Validated {len(model)} cubes, {len(RING_IDS)} moving cubes, 48 GIF frames.")


if __name__ == "__main__":
    build()
    RING_IDS = set(preview.groups[RING_GROUP])
    atlas = preview.texture()
    model = save_model(atlas)
    render_outputs(model, atlas)
