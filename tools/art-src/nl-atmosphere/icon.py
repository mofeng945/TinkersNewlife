from pathlib import Path

from PIL import Image, ImageDraw


def rain_mark():
    canvas = Image.new('RGB', (48, 48))
    draw = ImageDraw.Draw(canvas)
    for row in range(48):
        fade = 1 - min(1, abs(row - 29) / 27)
        draw.line((0, row, 47, row), fill=(14 + int(32 * fade), 25 + int(79 * fade), 49 + int(82 * fade)))
    draw.ellipse((23, 6, 41, 24), '#fdb878')
    draw.ellipse((23, 6, 41, 21), '#ffdd99')
    draw.rectangle((26, 16, 45, 17), '#8aa9bb')
    draw.rectangle((36, 14, 46, 15), '#8aa9bb')
    draw.polygon([(0, 25), (9, 17), (16, 23), (21, 19), (29, 26), (39, 18), (47, 23), (47, 35), (0, 35)], '#2b526d')
    draw.polygon([(0, 28), (10, 22), (22, 33), (32, 28), (35, 29), (47, 22), (47, 36), (0, 36)], '#1d3952')
    for left, top, span in [(2, 4, 3), (9, 2, 6), (17, 5, 3), (5, 14, 3), (21, 11, 2), (44, 5, 4), (44, 26, 3), (4, 30, 2)]:
        draw.line((left + span // 2, top, left, top + span), fill='#7ac8db')
    draw.rectangle((0, 36, 47, 47), '#14273c')
    draw.ellipse((4, 36, 44, 43), outline='#3f8799')
    draw.ellipse((11, 37, 37, 41), outline='#83d2d6')
    draw.polygon([(7, 20), (20, 20), (20, 18), (39, 18), (39, 25), (35, 25), (30, 29), (30, 32), (35, 35), (35, 38), (15, 38), (15, 35), (20, 32), (20, 29), (17, 26), (12, 25)], '#0d1c32')
    draw.polygon([(9, 21), (20, 21), (20, 24), (14, 24)], '#56879d')
    draw.polygon([(21, 19), (37, 19), (37, 23), (32, 24), (27, 29), (24, 29), (21, 25)], '#526687')
    draw.polygon([(21, 20), (31, 20), (26, 25), (23, 25)], '#7295ab')
    draw.line((8, 20, 19, 20), '#b8f5ed')
    draw.line((20, 18, 39, 18), '#fff1c5')
    draw.line((39, 18, 39, 24), '#f6ad6b')
    draw.line((34, 25, 30, 29), '#e29060')
    draw.line((17, 35, 32, 35), '#477590')
    draw.line((33, 36, 33, 37), '#dd8260')
    draw.polygon([(16, 8), (20, 14), (19, 17), (16, 18), (13, 17), (12, 14)], '#5dd9e2')
    draw.line((16, 10, 14, 14), '#defcef')
    draw.point((14, 15), '#ffffff')
    draw.line((8, 44, 16, 44), '#5499ab')
    draw.line((29, 44, 34, 44), '#f2a76e')
    draw.line((31, 46, 33, 46), '#9f6a61')
    return canvas.resize((144, 144), Image.Resampling.NEAREST)


if __name__ == '__main__':
    destination = Path(__file__).resolve().parents[3] / 'NLAtmosphere' / 'pack.png'
    with destination.open('xb') as output:
        rain_mark().save(output, format='PNG')
