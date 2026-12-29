"""Animates logo-512.png into logo-512.gif: python3 branding/animate_logo.py (needs Pillow).

The first frame is the still logo, pixel for pixel. In the others the heat creeps through the glass and back, a glint
runs over it, and sparks rise past it. Nothing but the logo itself is read, so run this again after changing it.
"""
import math
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
SIZE = 32
SCALE = 16
FRAMES = 24
DELAY = 80

OUTLINE = (29, 18, 24)
# The rows that the glass is on, and the pixels in it that are a reflection instead of glass.
GLASS_ROWS = range(11, 28)
SHINE = {(12, 13), (13, 13), (11, 14), (12, 14), (11, 15), (10, 16), (21, 23), (20, 24)}
GLINT = (12, 14)
# Where each spark starts, when, how many frames it lasts, and which way it drifts.
SPARKS = [(9, 27, 2, 14, -1), (24, 26, 7, 13, 1), (7, 20, 11, 11, -1), (26, 17, 14, 9, 1)]
SPARK_COLORS = [(255, 216, 108), (255, 172, 59), (248, 126, 41), (178, 56, 38)]


def glass_pixels(logo):
    """The pixels of the glass in each row, without the dark line around it."""
    rows = {}
    for y in GLASS_ROWS:
        line = [x for x in range(4, SIZE - 4) if logo.getpixel((x, y))[:3] == OUTLINE]
        left = max(x for x in line if x < SIZE // 2 and x + 1 not in line)
        right = min(x for x in line if x > SIZE // 2 and x - 1 not in line)
        rows[y] = range(left + 1, right)
    return rows


def draw(logo, frame):
    turn = frame / FRAMES * math.tau
    out = logo.copy()
    rows = glass_pixels(logo)
    glass = {(x, y) for y, row in rows.items() for x in row}

    # The glass without reflections, so that those stay in place while the colors behind them move.
    bare = logo.copy()
    for x, y in sorted(SHINE):
        aside = next(d for n in range(1, SIZE) for d in (-n, n) if (x + d, y) in glass and (x + d, y) not in SHINE)
        bare.putpixel((x, y), logo.getpixel((x + aside, y)))
    for y, row in rows.items():
        # Every row is a bit ahead of the one below it, which makes the edge of the heat ripple.
        creep = round(2.2 * math.sin(turn) + 0.8 * (math.sin(2 * turn + y * 0.6) - math.sin(y * 0.6)))
        for x in row[1:-1]:
            out.putpixel((x, y), bare.getpixel((min(max(x - creep, row[1]), row[-2]), y)))
    for spot in SHINE:
        out.putpixel(spot, logo.getpixel(spot))

    reach = {13: 1, 14: 2, 15: 3, 16: 2, 17: 1}.get(frame, 0)
    for n in range(1, reach + 1):
        for spot in ((GLINT[0] + n, GLINT[1]), (GLINT[0] - n, GLINT[1]), (GLINT[0], GLINT[1] + n), (GLINT[0], GLINT[1] - n)):
            if spot in glass:
                out.putpixel(spot, (255, 255, 255, 255))

    # The sparks stay behind the glass and the pipe, and inside the frame.
    wall = {(x, y) for x in range(3, 29) for y in range(3, 29)} - glass
    wall = {p for p in wall if logo.getpixel(p)[:3] != OUTLINE and not 14 <= p[0] <= 18}
    for x, y, start, life, drift in SPARKS:
        age = (frame - start) % FRAMES
        spot = x + drift * (age // 5 % 2), y - age
        if start <= frame and age < life and spot in wall:
            out.putpixel(spot, (*SPARK_COLORS[age * len(SPARK_COLORS) // life], 255))
    return out


def save_gif(frames, path):
    """In exactly the colors of the frames, with see-through corners."""
    colors = sorted({c for f in frames for _, c in f.getcolors(SIZE * SIZE) if c[3]})
    if len(colors) > 255:
        raise ValueError(f'{len(colors)} colors do not fit in a GIF')
    # 0 is see-through: the corners, and in later frames also whatever did not change.
    index = {c: i + 1 for i, c in enumerate(colors)}
    indexed = [[index.get(p, 0) for p in zip(*[iter(f.tobytes())] * 4)] for f in frames]
    out = []
    for i, pixels in enumerate(indexed):
        if i:
            pixels = [0 if p == before else p for p, before in zip(pixels, indexed[i - 1])]
        image = Image.frombytes('P', (SIZE, SIZE), bytes(pixels))
        image.putpalette([0, 0, 0] + [v for c in colors for v in c[:3]])
        out.append(image.resize((SIZE * SCALE, SIZE * SCALE), Image.NEAREST))
    out[0].save(path, save_all=True, append_images=out[1:], duration=DELAY, loop=0, transparency=0, disposal=1,
                optimize=False)


if __name__ == '__main__':
    still = Image.open(HERE / 'logo-512.png').convert('RGBA').resize((SIZE, SIZE), Image.NEAREST)
    save_gif([draw(still, i) for i in range(FRAMES)], HERE / 'logo-512.gif')
