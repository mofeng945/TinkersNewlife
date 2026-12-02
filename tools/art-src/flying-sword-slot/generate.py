"""Export the 16px Curios Flying Sword outline and its editable OpenRaster source.

Run from any directory with Python and Pillow. The live PNG is created only when
missing. An identical export is accepted, and a changed export needs a new path
through --output so existing project artwork stays protected.
"""

import argparse
import io
from pathlib import Path
import xml.etree.ElementTree as ET
import zipfile

from PIL import Image


# One character per pixel. Curios' original empty-slot icons use opaque #555555.
PIXELS = (
    "................",
    "........#.......",
    ".......#.#......",
    ".......#.#......",
    ".......#.#......",
    ".......#.#......",
    ".......#.#......",
    ".......#.#......",
    ".....###.###....",
    ".....#.....#....",
    "......##.##.....",
    ".......#.#......",
    ".......#.#......",
    ".......###......",
    "................",
    "................",
)
PALETTE = {".": (0, 0, 0, 0), "#": (85, 85, 85, 255)}
SOURCE_DIR = Path(__file__).resolve().parent
REPO_ROOT = SOURCE_DIR.parents[2]
DEFAULT_OUTPUT = (
    REPO_ROOT
    / "src/main/resources/assets/tinkersnewlife/textures/slot/empty_flying_sword_slot.png"
)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    args = parser.parse_args()

    assert len(PIXELS) == 16 and all(len(row) == 16 for row in PIXELS)
    image = Image.new("RGBA", (16, 16))
    image.putdata([PALETTE[pixel] for row in PIXELS for pixel in row])
    buffer = io.BytesIO()
    image.save(buffer, format="PNG")
    png = buffer.getvalue()

    args.output.parent.mkdir(parents=True, exist_ok=True)
    if args.output.exists():
        if args.output.read_bytes() != png:
            raise FileExistsError(f"Choose a new --output path for changed artwork: {args.output}")
    else:
        args.output.write_bytes(png)

    root = ET.Element("image", {"w": "16", "h": "16", "name": "Flying Sword Curios Slot"})
    stack = ET.SubElement(root, "stack")
    ET.SubElement(stack, "layer", {
        "name": "Curios gray sword outline",
        "src": "data/outline.png",
        "opacity": "1.0",
        "visibility": "visible",
        "composite-op": "svg:src-over",
        "x": "0",
        "y": "0",
    })
    source_path = SOURCE_DIR / "flying-sword-slot.ora"
    with zipfile.ZipFile(source_path, "w") as archive:
        archive.writestr("mimetype", "image/openraster", compress_type=zipfile.ZIP_STORED)
        archive.writestr("stack.xml", ET.tostring(root, encoding="utf-8", xml_declaration=True))
        archive.writestr("data/outline.png", png)
        archive.writestr("mergedimage.png", png)
        archive.writestr("Thumbnails/thumbnail.png", png)

    print(f"Exported {args.output} (16x16 RGBA)")
    print(f"Editable source {source_path}")


if __name__ == "__main__":
    main()
