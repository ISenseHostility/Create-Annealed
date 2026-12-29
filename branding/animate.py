"""Animates the headers, panels, machines and footer: python3 branding/animate.py (needs Pillow and numpy).

Every GIF starts with the still picture next to it, pixel for pixel, and nothing but that picture is read. So run this
again after changing one of the PNGs, or name the ones to do: python3 branding/animate.py footer header-install
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
DELAY = 80
OUTLINE = (29, 18, 24)
WHITE = (255, 255, 255)
SPARK_COLORS = [(255, 216, 108), (255, 172, 59), (248, 126, 41), (178, 56, 38)]


# Tools

def bump(value, start, end):
    """0 outside of start and end, and 1 in the middle of them."""
    return math.sin(math.pi * (value - start) / (end - start)) if start < value < end else 0.0


def near(distance, reach):
    """1 at a distance of 0, going down to 0 at reach."""
    return np.clip(1 - np.abs(distance) / reach, 0, 1)


def tint(out, mask, color, amount, steps=5):
    """Moves pixels towards a color. The amount goes in a few steps, which keeps it pixel art."""
    amount = np.round(np.broadcast_to(np.asarray(amount, float), mask.shape) * steps) / steps * mask
    mixed = out[..., :3] + (np.asarray(color, float) - out[..., :3]) * amount[..., None]
    out[..., :3] = np.where(amount[..., None] > 0, np.round(mixed), out[..., :3])


def is_color(still, *colors):
    return np.any([(still[..., :3] == c).all(-1) for c in colors], 0) & (still[..., 3] > 0)


def grid(still):
    y, x = np.mgrid[0:still.shape[0], 0:still.shape[1]]
    return x, y


def sparks(out, frame, frames, where, starts):
    """Each one has a place, a first frame, how many frames it lasts, and which way it drifts."""
    for x, y, start, life, drift in starts:
        age = frame - start
        if frame and 0 <= age < life:
            x, y = x + drift * (age // 5 % 2), y - age * 2 // 3
            if 0 <= y < out.shape[0] and where[y, x]:
                out[y, x, :3] = SPARK_COLORS[age * len(SPARK_COLORS) // life]


# Pictures

def header(still, frame, frames):
    """Heat leaves the soft glass, runs along the top and through the letters, and arrives in the bottle."""
    out = still.copy()
    x, y = grid(still)
    hot = is_color(still, (255, 238, 190), (255, 225, 137), (191, 169, 103)) & (x < 20) & (y > 5)
    bottle = is_color(still, (82, 127, 124), (105, 148, 147), (206, 235, 233), (102, 145, 144)) & (x > 220) & (y > 5)
    letters = (x > 20) & (x < 220) & (y > 6) & (y < 17) & (still[..., :3].min(-1) > 190)
    spot = (frame - 4) * 8
    tint(out, hot, WHITE, 0.6 * bump(frame, 0, 9))
    if frame:
        tint(out, (y == 1) | (y == 2) & (x > 0) & (x < out.shape[1] - 1), WHITE, 0.8 * near(x - spot, 14), 4)
        # In parts of 8 pixels, so that there are not too many colors.
        above = still[1, np.minimum(np.arange(out.shape[1]) // 8 * 8 + 4, out.shape[1] - 2), :3]
        tint(out, letters, np.broadcast_to(above, out.shape[:2] + (3,)), 0.9 * near(x - spot, 20), 3)
    shine = near(x - 224 + y - 6 - (frame - 34) * 1.5, 2)
    tint(out, bottle, WHITE, 0.8 * shine if 34 <= frame < 46 else 0)
    around = (x > 2) & (x < 21) & (y > 2) & ~hot & ~letters & ~is_color(still, OUTLINE)
    sparks(out, frame, frames, around, [(9, 11, 5, 11, -1), (14, 10, 12, 10, 1), (12, 9, 25, 9, -1), (8, 11, 33, 11, 1)])
    return out


def heat_scale(still, frame, frames):
    """A glow goes from hot to cold, and lights up the words that it passes."""
    out = still.copy()
    x, y = grid(still)
    left, right = 16, 304
    spot = left - 14 + (frame - 1) * (right - left + 28) / (frames - 2) if frame else -99
    bar = (y > 25) & (y < 40) & (x >= left) & (x < right) & ~is_color(still, OUTLINE)
    tint(out, bar, WHITE, 0.65 * near(x - spot, 14))
    dark = still[..., :3].max(-1) < 110
    for start, end in ((16, 76), (76, 140), (140, 180), (180, 235), (235, 304)):
        lit = max(0, min((spot - start) / 8 + 1, (end - spot) / 8 + 1, 1))
        tint(out, (y > 8) & (y < 25) & (x >= start) & (x < end) & ~dark, WHITE, 0.6 * lit, 3)
        if start == 180:
            # This is the part that the line at the bottom is about.
            tint(out, (y > 58) & (y < 71) & ~dark, WHITE, 0.6 * lit, 3)
    return out


def versions(still, frame, frames):
    """A shine over each number and seal in turn, while the dots of the loaders blink."""
    out = still.copy()
    x, y = grid(still)
    bright = still[..., :3].max(-1) > 140
    for card in range(3):
        x0 = round(card * out.shape[1] / 3)
        time = (frame - card * 6) % frames if frame else -99
        across = x - x0 + y
        number = bright & (x > x0 + 6) & (x < x0 + 62) & (y > 7) & (y < 25)
        tint(out, number, WHITE, 0.75 * near(across - 8 - time * 4, 6), 3)
        gold = still[..., 0].astype(int) - still[..., 2] > 60
        seal = gold & bright & (x > x0 + 70) & (x < x0 + 100) & (y > 5) & (y < 33)
        tint(out, seal, WHITE, 0.8 * near(across - 8 - time * 4, 7), 4)
        for row in range(3):
            dot = bright & (x > x0 + 6) & (x < x0 + 12) & (y > 41 + row * 9) & (y < 50 + row * 9)
            tint(out, dot, WHITE, 0.8 * bump(time, 26 + row * 4, 34 + row * 4), 3)
    return out


def machine(name):
    """What a machine's card has in common: the glow behind it breathes, and sparks rise from the hot part."""
    def draw(still, frame, frames):
        out = still.copy()
        x, y = grid(still)
        # Everything between the frame and the dark line around the machine.
        line = is_color(still, OUTLINE)
        behind = np.zeros_like(line)
        behind[4, 4] = True
        room = ~line & (x > 2) & (x < 69) & (y > 2) & (y < 69)
        while True:
            more = behind.copy()
            more[1:] |= behind[:-1]
            more[:-1] |= behind[1:]
            more[:, 1:] |= behind[:, :-1]
            more[:, :-1] |= behind[:, 1:]
            more &= room
            if (more == behind).all():
                break
            behind = more
        breath = round((0.5 - 0.5 * math.cos(4 * math.pi * frame / frames)) * 6) / 6
        glow = np.maximum(still[..., :3].astype(int) - still[4, 4, :3], 0) * behind[..., None]
        out[..., :3] = np.minimum(still[..., :3] + np.round(glow * 0.7 * breath), 255)
        color = still[..., :3].astype(int)
        hot = (color[..., 0] > 200) & (color[..., 0] - color[..., 2] > 100) & (x > 3) & (x < 68) & (y > 3) & (y < 68)
        MACHINES[name](still, out, frame, frames, x, y, hot, behind)
        return out
    return draw


def tunnel(still, out, frame, frames, x, y, hot, behind):
    # The heat runs along both bars.
    hot &= (x > 16) & (x < 35) & (y > 31) & (y < 48)
    wave = np.cos(2 * np.pi * ((x - y * 0.5) / 12 - frame / 12))
    tint(out, hot, (255, 240, 170), 0.65 * np.clip(wave, 0, 1) * min(1, frame / 3, (frames - frame) / 3))
    tint(out, hot, (214, 84, 24), 0.5 * np.clip(-wave, 0, 1) * min(1, frame / 3, (frames - frame) / 3))
    sparks(out, frame, frames, behind, [(13, 44, 4, 18, -1), (24, 58, 12, 16, 1), (12, 38, 20, 20, 1), (20, 60, 27, 18, -1),
                                        (13, 50, 30, 16, -1)])


def blower(still, out, frame, frames, x, y, hot, behind):
    # Two puffs, with which the glass gets rounder. The first is from above, where the pipe is.
    hot &= (y > 43) & (y < 65)
    for start in (4, 26):
        puff = bump(frame, start, start + 18)
        reach = near(np.hypot(x - 33, (y - 44) * 0.8) - (frame - start) * 1.6, 5)
        if puff > 0.35:
            wider = np.zeros_like(hot)
            wider[48:58, 1:] |= hot[48:58, :-1]
            wider[48:58, :-1] |= hot[48:58, 1:]
            stone = (np.ptp(still[..., :3].astype(int), axis=-1) < 24) & (still[..., 0] > 50)
            out[wider & ~hot & stone & (x < 30), :3] = (222, 118, 30)
        if start <= frame < start + 18:
            tint(out, hot, (255, 244, 180), 0.75 * reach)
    sparks(out, frame, frames, behind, [(19, 47, 8, 18, -1), (50, 45, 11, 18, 1), (16, 50, 14, 16, 1), (18, 48, 29, 18, -1),
                                        (52, 48, 32, 15, 1)])


def crucible(still, out, frame, frames, x, y, hot, behind):
    # The surface shimmers, and bubbles come up in it.
    color = still[..., :3].astype(int)
    glass = (color[..., 0] > 150) & (color[..., 1] > 130) & (color[..., 0] - color[..., 2] > 70)
    glass &= (x > 24) & (x < 47) & (y > 19) & (y < 31)
    wave = np.cos(2 * np.pi * ((x + 2 * y) / 22 - frame / 16))
    tint(out, glass, (255, 248, 196), 0.6 * np.clip(wave, 0, 1) * min(1, frame / 3, (frames - frame) / 3))
    for bx, by, start in ((33, 25, 6), (38, 26, 16), (35, 23, 25), (36, 28, 35)):
        age = frame - start
        ring = (np.abs(x - bx) <= 1) & (y == by) | (x == bx) & (np.abs(y - by) <= 1)
        if 0 <= age < 4:
            out[glass & (x == bx) & (y == by), :3] = WHITE
        elif 4 <= age < 8:
            out[glass & ring, :3] = WHITE
            out[glass & (x == bx) & (y == by), :3] = (226, 178, 74)
    above = (y < 26) & (y > 3) & ~glass | behind
    sparks(out, frame, frames, above, [(33, 23, 14, 24, -1), (38, 24, 24, 22, 1), (35, 21, 3, 20, 1), (31, 24, 28, 18, -1)])


def lantern(still, out, frame, frames, x, y, hot, behind):
    # The light inside gets brighter and shines on the glass, and a shine runs over it.
    color = still[..., :3].astype(int)
    pane = (x > 20) & (x < 51) & (y > 30) & (y < 51) & ~is_color(still, OUTLINE)
    light = pane & (color[..., 0] > 170) & (color[..., 1] > 165) & (color[..., 0] - color[..., 2] > 18)
    breath = 0.5 - 0.5 * math.cos(4 * math.pi * frame / frames)
    tint(out, pane & ~light, (255, 214, 120), 0.35 * breath * near(np.hypot(x - 35, y - 37), 17), 10)
    tint(out, light, (255, 240, 160), 0.8 * breath, 5)
    glass = (x > 20) & (x < 51) & (y > 20) & (y < 53) & (color.min(-1) > 60) & (np.ptp(color, axis=-1) < 60)
    if 18 <= frame < 34:
        tint(out, glass, WHITE, 0.8 * near(x - 20 + (y - 24) * 0.5 - (frame - 18) * 3, 4), 4)


MACHINES = {'annealing-tunnel': tunnel, 'blowing-machine': blower, 'crucible-furnace': crucible, 'globe-lantern': lantern}


def footer(still, frame, frames):
    """The belt runs. On the way to the next place, the glass gets the color and the shape of the one that is there."""
    step = 24
    out = still.copy()
    out[:14] = 0
    moved = frame * step // frames
    for y, way in ((14, 1), (22, -1)):
        out[y] = np.roll(still[y, :still.shape[1] // step * step], way * moved, 0)[np.arange(still.shape[1]) % (step * 13)]
    # The light spot on each wheel goes around the middle.
    around = [(0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1)]
    for wheel in range(5, still.shape[1], step):
        out[18, wheel, :3] = still[20, 5, :3]
        dx, dy = around[moved // 3 % 8]
        if wheel + dx < still.shape[1]:
            out[19 + dy, wheel + dx, :3] = still[18, 5, :3]

    glass = [still[:14, i * step + 2:i * step + 26] for i in range(13)]
    colors = []
    for picture in glass:
        shown = picture[picture[..., 3] > 0][:, :3]
        values, count = np.unique(shown, axis=0, return_counts=True)
        colors.append(values[count.argmax()].astype(float))
    time = moved / step
    for i in range(-1, 13):
        a, b = max(i, 0), min(i + 1, 12)
        now, done = (a, time) if time < 0.5 else (b, time - 1)
        picture = glass[now].copy()
        shift = (colors[b] - colors[a]) * round(done * 6) / 6
        picture[..., :3] = np.clip(picture[..., :3] + shift, 0, 255)
        # A small hop where the shape changes.
        up = int(abs(time - 0.5) < 0.1 and (glass[a][..., 3] != glass[b][..., 3]).any())
        x = i * step + 2 + moved
        for row in range(14):
            for column in range(24):
                if picture[row, column, 3] and 0 <= x + column < still.shape[1] and row >= up:
                    out[row - up, x + column] = picture[row, column]
    return out


PICTURES = {
    # File name: the function, how much larger the picture is than its pixels, and how many frames there are
    'heat-scale': (heat_scale, 3, 64),
    'lts-versions': (versions, 3, 48),
    'footer': (footer, 4, 24),
    **{name: (machine(name), 4, 48) for name in MACHINES},
    **{path.stem: (header, 3, 48) for path in sorted(HERE.glob('header-*.png'))},
}


def save_gif(frames, path, scale):
    """In the colors of the frames. Only where there are too many, those that are almost the same become one."""
    pixels = np.stack(frames).astype(int)
    code = np.where(pixels[..., 3] > 0, pixels[..., 0] << 16 | pixels[..., 1] << 8 | pixels[..., 2], -1)
    codes, where, count = np.unique(code, return_inverse=True, return_counts=True)
    # The colors of the still picture come first.
    count = count + np.isin(codes, code[0]) * code.size
    rgb = np.stack([codes >> 16, codes >> 8 & 255, codes & 255], 1)
    order = [i for i in np.argsort(-count, kind='stable') if codes[i] >= 0]
    for apart in range(0, 99, 2):
        keep = []
        for i in order:
            if not keep or np.abs(rgb[keep] - rgb[i]).max(1).min() > apart - 1:
                keep.append(i)
                if len(keep) > 255:
                    break
        if len(keep) <= 255:
            break
    index = np.array([0 if codes[i] < 0 else 1 + np.abs(rgb[keep] - rgb[i]).sum(1).argmin() for i in range(len(codes))], 'uint8')
    indexed = index[where].reshape(code.shape)
    # What stays the same is see-through in the next frame, which makes the file a lot smaller. That does not work when
    # something moves away from a place that is see-through itself.
    clears = ((indexed[1:] == 0) & (indexed[:-1] != 0)).any() or (indexed[0] == 0).any() and (indexed[-1] != 0)[indexed[0] == 0].any()
    if not clears:
        indexed[1:][indexed[1:] == indexed[:-1].copy()] = 0
    out = []
    for frame in indexed:
        image = Image.fromarray(frame.repeat(scale, 0).repeat(scale, 1), 'P')
        image.putpalette([0, 0, 0, *rgb[keep].ravel().tolist()])
        out.append(image)
    out[0].save(path, save_all=True, append_images=out[1:], duration=DELAY, loop=0, transparency=0,
                disposal=2 if clears else 1, optimize=False)


def animate(name):
    draw, scale, frames = PICTURES[name]
    still = np.array(Image.open(HERE / f'{name}.png').convert('RGBA'))[::scale, ::scale]
    pictures = [draw(still, i, frames) for i in range(frames)]
    if (pictures[0] != still).any():
        raise ValueError(f'The first frame of {name} is not the same as the picture')
    save_gif(pictures, HERE / f'{name}.gif', scale)


if __name__ == '__main__':
    for name in sys.argv[1:] or PICTURES:
        animate(name)
