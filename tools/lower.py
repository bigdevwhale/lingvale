"""The lower valley, opened below the map for a village of many houses: the valley picture upside down, so the path and
the stream run on, but with the trees along the edges standing upright again (each group is cut where only grass is
around it and put back the right way up in its own place). The corners where the map's top (the sky, the trees cut by
it) comes out get grass and a whole tree instead. valley_<season>_low.webp next to each valley picture.

    python tools/lower.py
"""
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
SEASONS = ["bg", "spring", "autumn", "winter", "dusk"]

# Tree groups on the edges, (x0, x1, y0, y1) in the picture, with only grass around each.
UPRIGHT = [(0, .08, .107, .166), (0, .105, .177, .261), (0, .108, .345, .487), (0, .095, .686, .829),
           (.95, 1, .143, .194), (.89, 1, .224, .375), (.93, 1, .375, .427), (.89, 1, .497, .64), (.93, 1, .67, .733),
           (.91, 1, .739, .898), (.855, 1, .911, .997)]
# (source box in the picture, where its top-left goes on the lower valley, mirrored sideways): grass over a cut tree or
# the sky, then a whole tree. The grass comes from a clear stretch by the left edge, where it is as dark as by the trees.
GRASS = (0, .2, .256, .345)
MEADOW = (.12, .32, .62, .69)
PATCHES = [(GRASS, (0, 0), False), (GRASS, (0, .04), False), ((0, .108, .345, .487), (0, 0), False),        # top left, under the map
           *[(MEADOW, (x, y), False) for y in (.925, .955) for x in (.15, .33, .51, .66)],                                # the sky at the bottom
           (GRASS, (0, .855), False), (GRASS, (0, .925), False), ((0, .095, .686, .829), (0, .85), False),  # bottom left
           (GRASS, (.8, .845), True), (GRASS, (.8, .925), True), ((.91, 1, .739, .898), (.91, .84), False)]  # bottom right
FEATHER = 10


def paste(dst, src, box, at, mirror=False):
    """Puts the [box] of [src] onto [dst] at [at], fading in over a few pixels on every side that isn't the picture's edge."""
    H, W = src.shape[:2]
    x0, x1, y0, y1 = round(box[0] * W), round(box[1] * W), round(box[2] * H), round(box[3] * H)
    dx, dy = round(at[0] * W), round(at[1] * H)
    w, h = min(x1 - x0, W - dx), min(y1 - y0, H - dy)
    piece = src[y0:y0 + h, x0:x0 + w].astype(np.float32)
    if mirror: piece = piece[:, ::-1]
    ramp = lambda n, lo, hi: np.minimum(np.minimum(np.arange(n) + 1 if lo else np.full(n, FEATHER), (np.arange(n)[::-1] + 1) if hi else np.full(n, FEATHER)), FEATHER) / FEATHER
    mx = ramp(w, dx > 0, dx + w < W)
    my = ramp(h, dy > 0, dy + h < H)
    m = (my[:, None] * mx[None, :])[..., None]
    area = dst[dy:dy + h, dx:dx + w].astype(np.float32)
    dst[dy:dy + h, dx:dx + w] = (piece * m + area * (1 - m)).round().astype(np.uint8)


def lower(a):
    out = a[::-1].copy()
    for x0, x1, y0, y1 in UPRIGHT:
        paste(out, a, (x0, x1, y0, y1), (x0, 1 - y1))
    for box, at, mirror in PATCHES:
        paste(out, a, box, at, mirror)
    return out


def main():
    for s in SEASONS:
        name = "valley_bg" if s == "bg" else f"valley_{s}"
        a = np.array(Image.open(RES / f"{name}.webp").convert("RGB"))
        Image.fromarray(lower(a)).save(RES / f"{name}_low.webp", "WEBP", quality=90, method=6)
        print(name)


if __name__ == "__main__":
    main()
