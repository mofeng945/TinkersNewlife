from pathlib import Path

from PIL import Image, ImageColor


PIXELS = (
    "................",
    ".........oo.....",
    "........oHHo....",
    ".......oHttTo...",
    "......oHttTTHo..",
    ".....oHttTTHHCo.",
    "....oHttTsHHCpo.",
    "...oHttTssHCpPo.",
    "..oHttTssHCpPwo.",
    ".oHttTssHCpPwpo.",
    ".oStTssHCpPwpo..",
    ".oSssHCspPwpo...",
    "..oSHCspPwpo....",
    "...oSspPwpo.....",
    "....oSpwpo......",
    ".....oooo.......",
)

PALETTE = {
    ".": "#00000000",
    "o": "#25212f",
    "H": "#70d5c7",
    "t": "#37aaa2",
    "T": "#247b80",
    "s": "#235259",
    "S": "#16454d",
    "C": "#eb7863",
    "p": "#a89a93",
    "P": "#d6c6ab",
    "w": "#fae7c2",
}

# 铜扣沿封面透视方向排列，与页口保持一像素间隔。
CLASP = {
    (9, 5): "#f2ae83",
    (8, 6): "#f8c499",
    (7, 7): "#e68c73",
    (8, 7): "#ad554f",
}


def main():
    folder = Path(__file__).parent
    sprite = Image.new("RGBA", (16, 16))
    for row_index, row in enumerate(PIXELS):
        assert len(row) == sprite.width
        for column_index, pixel in enumerate(row):
            sprite.putpixel((column_index, row_index), ImageColor.getcolor(PALETTE[pixel], "RGBA"))
    for coordinate, color in CLASP.items():
        sprite.putpixel(coordinate, ImageColor.getcolor(color, "RGBA"))
    sprite.save(folder / "spellbook-base.png")

    preview = Image.new("RGB", (192, 192), "#39333f")
    enlarged = sprite.resize(preview.size, Image.Resampling.NEAREST)
    preview.paste(enlarged, mask=enlarged.getchannel("A"))
    preview.paste(sprite, (8, 8), sprite.getchannel("A"))
    preview.save(folder / "spellbook-base-preview.png")


if __name__ == "__main__":
    main()
