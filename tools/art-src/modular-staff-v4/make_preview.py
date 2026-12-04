"""Generate the layered staff mesh and its orthographic review renders."""

import base64
import io
import json
import math
from pathlib import Path
import uuid

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont


ROOT = Path(__file__).resolve().parent
BG = (33, 27, 43)
MATERIALS = {
    # Color, opacity, emissive contribution
    "ivory": ((221, 205, 180), 1, 0),
    "gold": ((198, 146, 75), 1, 0),
    "edge": ((252, 214, 144), 1, 0),
    "shadow_gold": ((112, 69, 50), 1, 0),
    "leather": ((103, 74, 124), 1, 0),
    "rune": ((190, 123, 226), 1, .20),
    "amethyst": ((166, 91, 201), 1, .12),
    "pearl": ((255, 223, 234), 1, .08),
    "inner": ((245, 105, 224), 1, .46),
    "inner_light": ((255, 213, 248), 1, .65),
    "shell": ((193, 155, 250), .23, 0),
    "shell_edge": ((230, 202, 255), .40, .08),
}
PARTS = ("spell_core", "tough_binding", "tool_handle", "tough_handle")
GROUPS = (*PARTS, "core_rotor", "crystal_shell", "floating_ring")
ORBIT = np.array([0, 54.5, 0])
CORE = np.array([0, 55.8, 0])
meshes = []


def mesh(group, name, vertices, faces, materials):
    meshes.append((group, name, np.asarray(vertices, dtype=float), faces, materials))


def skin(group, name, rings, material, alternate=None, triangulate=False, caps=True, closed=False, reverse=False):
    vertices = np.asarray(rings).reshape((-1, 3))
    count, sides = len(rings), len(rings[0])
    faces, materials = [], []
    for row in range(count if closed else count - 1):
        for side in range(sides):
            a, b = row * sides + side, row * sides + (side + 1) % sides
            c, d = ((row + 1) % count) * sides + (side + 1) % sides, ((row + 1) % count) * sides + side
            panels = [(a, b, c), (a, c, d)] if triangulate else [(a, b, c, d)]
            faces.extend(panels)
            materials.extend(alternate(row, side, i) if alternate else material for i in range(len(panels)))
    if caps and not closed:
        for row in (0, count - 1):
            first = len(vertices)
            vertices = np.vstack((vertices, np.mean(rings[row], axis=0)))
            for side in range(sides):
                edge = (row * sides + side, row * sides + (side + 1) % sides)
                faces.append((first, *edge[::-1]) if row == 0 else (first, *edge))
                materials.append(material)
    if reverse:
        faces = [face[::-1] for face in faces]
    mesh(group, name, vertices, faces, materials)


def loft(group, name, profile, material, sides=8, center=(0, 0, 0), facets=None, triangles=False):
    rings = []
    for y, radius, depth, turn in profile:
        angles = np.arange(sides) * math.tau / sides + math.radians(turn)
        rings.append(np.column_stack((radius * np.cos(angles), np.full(sides, y),
                                      depth * np.sin(angles))) + center)
    skin(group, name, rings, material, facets, triangles, reverse=True)


def lathe(group, name, profile, material, sides=8):
    loft(group, name, [(y, r, r, 22.5) for y, r in profile], material, sides)


def tube(group, name, path, widths, depths, material, sides=6, closed=False, plane="xy", facets=None):
    path = np.asarray(path, dtype=float)
    widths = np.broadcast_to(widths, (len(path),))
    depths = np.broadcast_to(depths, (len(path),))
    normal = np.array([0, 0, 1]) if plane == "xy" else np.array([0, 1, 0])
    rings = []
    for i, point in enumerate(path):
        before = path[(i - 1) % len(path)] if i or closed else point
        after = path[(i + 1) % len(path)] if i < len(path) - 1 or closed else point
        tangent = after - before
        cross = np.cross(normal, tangent)
        cross /= np.linalg.norm(cross)
        binormal = np.cross(tangent / np.linalg.norm(tangent), cross)
        theta = np.arange(sides) * math.tau / sides
        rings.append(point + np.outer(np.cos(theta) * widths[i], cross)
                     + np.outer(np.sin(theta) * depths[i], binormal))
    skin(group, name, rings, material, facets, closed=closed)


def gem(group, name, center, radius, height, material):
    loft(group, name, [(-height / 2, radius * .3, radius * .3, 30),
                      (-height * .12, radius, radius, 30),
                      (height * .22, radius * .82, radius * .82, 30),
                      (height / 2, radius * .26, radius * .26, 30)],
         material, sides=6, center=center, triangles=True)


def build_handles():
    lathe("tough_handle", "tapered octagonal shaft",
          [(1.8, .48), (3.3, .66), (10, .56), (20, .63), (24.4, .72)], "ivory")
    lathe("tough_handle", "chamfered pommel",
          [(0, .10), (.4, .47), (1, .61), (1.35, .91), (2.1, .91), (2.65, .63), (3, .64)], "gold")
    lathe("tough_handle", "pommel purple fillet", [(2.83, .65), (3.05, .67), (3.24, .60)], "amethyst")
    lathe("tough_handle", "beveled coupling", [(23.8, .69), (24, .94), (24.42, .94), (24.66, .72)], "gold")
    lathe("tool_handle", "upper tapered shaft", [(24.2, .68), (27, .74), (34.3, .72), (38.6, .63)], "ivory")
    lathe("tool_handle", "contoured grip", [(26.6, .72), (27.2, .85), (29.4, .93), (32.3, .87), (34.4, .72)], "leather")
    theta = np.linspace(0, math.tau * 7, 112)
    y = np.linspace(27.2, 34.15, len(theta))
    radius = np.interp(y, [27.2, 29.4, 32.3, 34.4], [.86, .94, .88, .73]) + .04
    tube("tool_handle", "spiral grip wire", np.column_stack((radius * np.cos(theta), y, radius * np.sin(theta))),
         .055, .055, "edge", plane="xz")
    for y in (27, 34.35):
        lathe("tool_handle", f"grip ferrule {y}", [(y - .28, .75), (y - .12, .98), (y + .10, .98), (y + .3, .77)], "gold")
    for a in np.arange(4) * math.pi / 2:
        profile = [(math.cos(a) * r, y, math.sin(a) * r) for y, r in [(34.7, .72), (36.2, .72), (37.9, .68)]]
        tube("tool_handle", f"shaft fluting {a:.2f}", profile, [.04, .085, .04], .045, "edge")


def build_crown():
    lathe("tough_binding", "crown socket", [(37.75, .67), (38.2, 1.25), (38.6, 1.25), (39.05, 1.03),
          (40.1, 1.03), (40.4, 1.28), (40.8, 1.2), (41.3, .67)], "gold")
    lathe("tough_binding", "upper throat", [(40.8, .70), (42, .6), (44.1, .48), (46.7, .32)], "ivory")
    for sign in (-1, 1):
        petal = np.array([(0, 41.4, 0), (.65, 42.4, .18), (1.5, 43.8, .35), (2.05, 45.3, .3),
                          (2.0, 46.6, .22), (1.35, 48, .16), (.82, 49.1, .12)])
        petal[:, 0] *= sign
        tube("tough_binding", f"sculpted petal {sign}", petal, [.16, .46, .65, .57, .46, .24, .025],
             [.13, .30, .40, .36, .26, .18, .025], "gold",
             facets=lambda row, side, i: "edge" if side in (0, 3) else "gold")
        petal[:, 2] -= .28
        tube("tough_binding", f"violet petal inlay {sign}", petal[1:-1], [.04, .16, .21, .13, .02],
             .09, "amethyst")
    lathe("tough_binding", "crystal collet", [(48.4, .28), (48.7, .64), (49.05, .93), (49.37, .95), (49.62, .58)], "gold")
    angles = np.radians(np.linspace(63, 289, 33))
    arc = np.column_stack((4.52 * np.cos(angles), 55.7 + 8.35 * np.sin(angles), .30 + .30 * np.cos(angles)))
    t = np.linspace(0, 1, len(angles))
    breadth = .025 + .49 * np.sin(math.pi * t) ** .77 + .22 * t
    tube("tough_binding", "crescent sculpted bevel", arc, breadth, .58 * breadth + .05, "gold", sides=8,
         facets=lambda row, side, i: ("edge" if side in (0, 3) else "shadow_gold" if side == 5 else "gold"))
    inset = arc.copy()
    inset[:, 0] *= .94
    inset[:, 2] -= .32
    tube("tough_binding", "raised ivory crescent fillet", inset[2:-2], breadth[2:-2] * .28, .09, "ivory")
    for i in (5, 10, 15, 21, 27):
        x, y, z = arc[i]
        for sign in (-1, 1):
            gem("tough_binding", f"crescent bezel {i} {sign}", (x, y, z + sign * .32), .49, .88, "edge")
            gem("tough_binding", f"crescent stone {i} {sign}", (x, y, z + sign * .55), .32, .65,
                "amethyst" if i % 2 else "pearl")
    for i in (7, 8, 12, 13, 17, 18, 23, 24):
        x, y, z = arc[i]
        gem("tough_binding", f"crescent bead {i}", (x, y, z - .36), .13, .25, "shadow_gold")


def build_crystal_and_orbit():
    loft("crystal_shell", "translucent cut crystal",
         [(49.35, .05, .05, 30), (51.35, 1.29, .96, 30), (55.45, 1.87, 1.44, 30),
          (59.22, 1.57, 1.23, 30), (62.8, .06, .05, 30)], "shell", sides=6, triangles=True,
         facets=lambda row, side, i: "shell_edge" if (row + side + i * 2) % 7 == 0 else "shell")
    loft("core_rotor", "emissive cut spindle",
         [(50.9, .03, .03, 0), (53, .66, .55, 18), (55.8, 1.0, .78, 46),
          (58.35, .68, .50, 74), (61.05, .04, .03, 98)], "inner", sides=5, triangles=True,
         facets=lambda row, side, i: "inner_light" if (side + row + i) % 4 == 0 else "inner")
    for i, a in enumerate(np.radians([24, 144, 260])):
        p = np.array([(math.cos(a + t) * r, y, math.sin(a + t) * r)
                      for y, r, t in [(52.7, .76, 0), (54.4, 1.08, .4), (56.6, 1.1, .85), (58.7, .72, 1.15)]])
        tube("core_rotor", f"light vein {i}", p, [.025, .069, .064, .022], .048, "inner_light")
    theta = np.arange(56) * math.tau / 56
    radius = 6.05
    orbit = ORBIT + np.column_stack((radius * np.cos(theta), np.zeros(len(theta)), radius * np.sin(theta)))
    tube("floating_ring", "beveled floating orbit", orbit, .32, .22, "gold", sides=8, closed=True, plane="xz",
         facets=lambda row, side, i: "edge" if side in (1, 2) else "shadow_gold" if side in (5, 6) else "gold")
    for r in (5.86, 6.23):
        lip = ORBIT + np.column_stack((r * np.cos(theta), np.full(len(theta), .155), r * np.sin(theta)))
        tube("floating_ring", f"filigree rail {r}", lip, .045, .04, "edge", closed=True, plane="xz")
    for i in range(18):
        a = i * math.tau / 18
        x, z = radius * math.cos(a), radius * math.sin(a)
        gem("floating_ring", f"violet link {i}", (x, ORBIT[1] + .23, z), .17, .13,
            "rune" if i % 3 == 0 else "shadow_gold")
    for i, (a, size, tone) in enumerate([(12, .57, "pearl"), (143, .38, "amethyst"), (256, .46, "rune")]):
        a = math.radians(a)
        x, z = radius * math.cos(a), radius * math.sin(a)
        gem("floating_ring", f"orbit collet {i}", (x, ORBIT[1], z), size + .14, .71, "edge")
        gem("floating_ring", f"orbit jewel {i}", (x, ORBIT[1] + .43, z), size, .55, tone)
        gem("floating_ring", f"orbit underside jewel {i}", (x, ORBIT[1] - .36, z), size * .68, .39, tone)


def rotate(axis, angle):
    c, s = math.cos(angle), math.sin(angle)
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def pose(group, vertices, phase):
    if group == "floating_ring":
        tilt = rotate("z", math.radians(-19))
        spin = tilt @ rotate("y", phase * math.tau)
        return (vertices - ORBIT) @ spin.T + ORBIT + [0, .4 * math.sin(phase * math.tau * 2), 0]
    if group == "core_rotor":
        return (vertices - CORE) @ rotate("y", phase * math.tau * 2).T + CORE
    return vertices


def raster_triangle(target, zbuffer, points, color, alpha):
    height, width = zbuffer.shape
    lo = np.maximum(np.floor(points[:, :2].min(axis=0)).astype(int), 0)
    hi = np.minimum(np.ceil(points[:, :2].max(axis=0)).astype(int) + 1, [width, height])
    if np.any(lo >= hi):
        return
    x0, y0 = lo
    x1, y1 = hi
    x, y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
    a, b, c = points
    denominator = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
    if abs(denominator) < 1e-8:
        return
    u = ((b[1] - c[1]) * (x - c[0]) + (c[0] - b[0]) * (y - c[1])) / denominator
    v = ((c[1] - a[1]) * (x - c[0]) + (a[0] - c[0]) * (y - c[1])) / denominator
    w = 1 - u - v
    depth = u * a[2] + v * b[2] + w * c[2]
    buffer = zbuffer[y0:y1, x0:x1]
    mask = (u >= 0) & (v >= 0) & (w >= 0) & (depth > buffer)
    pixels = target[y0:y1, x0:x1]
    pixels[mask] = pixels[mask] * (1 - alpha) + color * alpha
    buffer[mask] = depth[mask]


def render(yaw, pitch, phase=0, size=(410, 1020), center_y=32, scale=14.5, shell=True):
    width, height = size
    rgb = np.empty((height, width, 4), dtype=float)
    rgb[:] = (*BG, 0)
    zbuffer = np.full((height, width), -np.inf)
    yaw, pitch = map(math.radians, (yaw, pitch))
    right = np.array([math.cos(yaw), 0, math.sin(yaw)])
    camera = np.array([math.sin(yaw) * math.cos(pitch), math.sin(pitch), -math.cos(yaw) * math.cos(pitch)])
    up = np.cross(right, camera)
    light = np.array([-.49, .59, -.64])
    light /= np.linalg.norm(light)
    transparent = []
    for group, _, verts, faces, materials in meshes:
        if not shell and group == "crystal_shell":
            continue
        vertices = pose(group, verts, phase)
        centered = vertices - [0, center_y, 0]
        screen = np.column_stack((width / 2 + centered @ right * scale, height / 2 - centered @ up * scale, centered @ camera))
        centroid = vertices.mean(axis=0)
        for face, material in zip(faces, materials):
            polygon = vertices[list(face)]
            normal = np.cross(polygon[1] - polygon[0], polygon[2] - polygon[0])
            length = np.linalg.norm(normal)
            if length < 1e-9:
                continue
            normal /= length
            color, alpha, glow = MATERIALS[material]
            if group == "crystal_shell":
                if normal @ (polygon.mean(axis=0) - centroid) < 0:
                    normal = -normal
                if normal @ camera <= 0:
                    continue
                alpha *= .8 + .45 * (1 - normal @ camera)
            elif normal @ camera < 0:
                normal = -normal
            diffuse = .47 + .53 * max(0, normal @ light)
            reflected = (2 * (normal @ light) * normal - light) @ camera
            highlight = max(0, reflected) ** 16 * (38 if material in ("gold", "edge", "shell_edge") else 12)
            shade = np.clip(np.array(color) * (diffuse * (1 - glow) + glow) + highlight, 0, 255)
            shade = np.append(shade, 255 * glow)
            for i in range(1, len(face) - 1):
                points = screen[[face[0], face[i], face[i + 1]]]
                if alpha < 1:
                    transparent.append((points[:, 2].mean(), points, shade, alpha))
                else:
                    raster_triangle(rgb, zbuffer, points, shade, 1)
    for _, points, color, alpha in sorted(transparent, key=lambda face: face[0]):
        raster_triangle(rgb, zbuffer, points, color, alpha)
    light_mask = Image.fromarray(rgb[:, :, 3].astype(np.uint8))
    bloom = np.asarray(light_mask.filter(ImageFilter.GaussianBlur(scale * .17)), dtype=float) / 255
    lit = rgb[:, :, :3] + bloom[:, :, None] * [49, 14, 46]
    return Image.fromarray(np.clip(lit, 0, 255).astype(np.uint8))


def export_model():
    atlas = Image.new("RGBA", (len(MATERIALS) * 8, 8))
    for i, (color, alpha, _) in enumerate(MATERIALS.values()):
        atlas.paste((*color, round(alpha * 255)), (i * 8, 0, i * 8 + 8, 8))
    image = io.BytesIO()
    atlas.save(image, format="PNG")
    group_elements = {group: [] for group in GROUPS}
    elements = []
    for group, name, vertices, faces, materials in meshes:
        ident = str(uuid.uuid5(uuid.NAMESPACE_URL, "tnl/staff-v4/" + name))
        group_elements[group].append(ident)
        export_faces = {}
        for index, (face, material) in enumerate(zip(faces, materials)):
            indices = [str(i) for i in face]
            u = list(MATERIALS).index(material) * 8
            uv = [[u + 2, 2], [u + 6, 2], [u + 6, 6], [u + 2, 6]]
            export_faces[str(index)] = {"vertices": indices, "uv": dict(zip(indices, uv)), "texture": 0}
        elements.append({"name": name, "uuid": ident, "type": "mesh", "origin": [0, 0, 0],
                         "vertices": {str(i): point.tolist() for i, point in enumerate(vertices)}, "faces": export_faces})

    def bone(name, origin, children, rotation=(0, 0, 0)):
        return {"name": name, "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "tnl/staff-v4/bone/" + name)),
                "origin": list(origin), "rotation": list(rotation), "children": children}

    rotor = bone("crystal_core_rotor", CORE, group_elements["core_rotor"])
    shell = bone("crystal_shell", CORE, group_elements["crystal_shell"])
    ring = bone("floating_ring", ORBIT, group_elements["floating_ring"])
    mount = bone("orbit_mount", ORBIT, [ring], [0, 0, -19])
    group_elements["spell_core"].extend([rotor, shell])
    group_elements["tough_binding"].append(mount)

    def animator(node, channel, samples):
        keyframes = []
        for time, value in samples:
            keyframes.append({"channel": channel, "time": time, "interpolation": "linear",
                              "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"{node['uuid']}/{channel}/{time}")),
                              "data_points": [{"x": "0", "y": str(value), "z": "0"}]})
        return node["uuid"], {"name": node["name"], "type": "bone", "keyframes": keyframes}

    spin_times = [(i * .6, i * 45) for i in range(9)]
    model = {
        "meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
        "name": "modular_staff_review_v4", "resolution": {"width": atlas.width, "height": atlas.height},
        "elements": elements, "outliner": [bone(part, [0, 0, 0], group_elements[part]) for part in PARTS],
        "textures": [{"name": "staff-materials.png", "id": "0", "mode": "bitmap",
                      "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "tnl/staff-v4/materials")),
                      "width": atlas.width, "height": atlas.height,
                      "uv_width": atlas.width, "uv_height": atlas.height,
                      "source": "data:image/png;base64," + base64.b64encode(image.getvalue()).decode()}],
        "animations": [{"uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "tnl/staff-v4/idle")),
                        "name": "animation.modular_staff.idle", "length": 4.8, "loop": "loop",
                        "animators": dict([
                            animator(ring, "rotation", spin_times),
                            animator(rotor, "rotation", [(t, value * 2) for t, value in spin_times]),
                            animator(mount, "position", [(i * .3, round(.4 * math.sin(i * math.pi / 4), 5))
                                                        for i in range(17)]),
                        ])}],
    }
    model_path = ROOT / "modular-staff-v4.bbmodel"
    model_path.write_text(json.dumps(model, separators=(",", ":")), encoding="utf8")
    saved = json.loads(model_path.read_text(encoding="utf8"))

    def references(nodes):
        for node in nodes:
            if isinstance(node, str):
                yield node
            else:
                yield from references(node["children"])

    refs = list(references(saved["outliner"]))
    assert len(refs) == len(set(refs)) == len(elements)
    assert set(refs) == {e["uuid"] for e in elements}
    for element in saved["elements"]:
        for face in element["faces"].values():
            assert set(face["vertices"]).issubset(element["vertices"])
    atlas.save(ROOT / "staff-materials.png")


def outputs():
    title = ImageFont.truetype("C:/Windows/Fonts/msyhbd.ttc", 37)
    label = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 23)
    board = Image.new("RGB", (1780, 1220), BG)
    draw = ImageDraw.Draw(board)
    draw.text((60, 33), "模块化魔杖 · 切面晶体与浮动环", font=title, fill="#f5dedb")
    draw.text((62, 91), "正交三视图与四分之三视角", font=label, fill="#c9add4")
    for i, (yaw, pitch, name) in enumerate([(0, 0, "正视"), (90, 0, "右侧"), (180, 0, "背视"), (30, 11, "立体视角")]):
        x = 25 + i * 440
        board.paste(render(yaw, pitch), (x, 126))
        draw.text((x + 205, 1170), name, anchor="mm", font=label, fill="#e3c9e8")
    board.save(ROOT / "modular-staff-v4-views.png")
    detail = Image.new("RGB", (1300, 670), BG)
    draw = ImageDraw.Draw(detail)
    for i, (show_shell, name) in enumerate([(True, "双层晶体"), (False, "发光内芯结构")]):
        closeup = render(29, 11, .09, (650, 590), 53, 25, shell=show_shell)
        detail.paste(closeup, (i * 650, 64))
        draw.text((i * 650 + 325, 36), name, anchor="mm", font=label, fill="#f5dedb")
    detail.save(ROOT / "layered-crystal-detail.png")
    frames = [render(29, 11, i / 32, (470, 510), 53, 21) for i in range(32)]
    output = ROOT / "layered-crystal-motion.gif"
    frames[0].save(output, save_all=True, append_images=frames[1:], duration=150, disposal=2, loop=0)
    with Image.open(output) as animated:
        assert animated.n_frames == 32 and animated.info["loop"] == 0


if __name__ == "__main__":
    build_handles()
    build_crown()
    build_crystal_and_orbit()
    for group, _, vertices, _, _ in meshes:
        assert np.allclose(pose(group, vertices, 0), pose(group, vertices, 1))
    export_model()
    outputs()
    print(f"Validated {len(meshes)} meshes, {sum(len(m[3]) for m in meshes)} faces and 32 animation frames.")
