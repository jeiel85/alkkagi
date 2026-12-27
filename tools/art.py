"""Turns the pictures in art/ into the game's resources.

python tools/art.py [--preview sheet.png]
Each picture was drawn on one plain colour: that colour is taken away (see-through), the picture is cut to the thing itself and made small.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art"; RES = ROOT / "app/src/main/res/drawable-nodpi"
RES.mkdir(parents=True, exist_ok=True)

def cut(name, longest, square=False, part=None, to=None):
    """The thing of a picture (or of a `part` of it, given as left, top, right and foot in parts of the whole) without the plain colour around it: see-through where the colour is the ground's,
    with the ground's tint taken out of the soft edge. Kept under its own name, or as `to`."""
    im = Image.open(ART / f"{name}.png").convert("RGB")
    if part: im = im.crop([round(v * n) for v, n in zip(part, im.size * 2)])
    rgb = np.asarray(im).astype(np.float32)
    edge = np.concatenate([rgb[:12].reshape(-1, 3), rgb[-12:].reshape(-1, 3), rgb[:, :12].reshape(-1, 3), rgb[:, -12:].reshape(-1, 3)]); ground = np.median(edge, axis=0)
    if ground[0] > 200 and ground[2] > 200 and ground[1] < 60:
        # A magenta ground: nothing of the thing itself is magenta, so how much of it a dot of the soft edge has says how much of the ground is seen through there.
        a = np.clip(1.04 - (np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]) / (min(ground[0], ground[2]) - ground[1]) * 1.12, 0, 1)
    else: far = np.sqrt(((rgb - ground) ** 2).sum(axis=2)); a = np.clip((far - 18) / 30, 0, 1); a = a * a * (3 - 2 * a)
    clear = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .05), 0, 255)
    ys, xs = np.where(a > .2); x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    if square:  # a round thing keeps its middle in the middle
        half = max(x1 - x0, y1 - y0) // 2 + 4; cx, cy = (x0 + x1) // 2, (y0 + y1) // 2; x0, x1, y0, y1 = cx - half, cx + half, cy - half, cy + half
    im = Image.fromarray(np.dstack([clear, a * 255]).astype(np.uint8), "RGBA").crop((int(x0), int(y0), int(x1), int(y1)))
    scale = longest / max(im.size); im = im.resize((round(im.width * scale), round(im.height * scale)), Image.LANCZOS)
    out = RES / f"{to or name.replace('-', '_')}.webp"; im.save(out, "WEBP", quality=90, method=6)
    print(f"{to or name}: ground #{int(ground[0]):02X}{int(ground[1]):02X}{int(ground[2]):02X}, {im.size}, {out.stat().st_size // 1024} KB"); return im

made = [cut("stone-black", 220, True), cut("stone-white", 220, True)]
# The stones of the title, seen from low: both are in one picture, the white one over the black one.
made += [cut("stones-low", 620, part=(0, .5, 1, 1), to="low_black"), cut("stones-low", 440, part=(0, 0, 1, .5), to="low_white")]
# The title: the board seen along its length, and the room behind it (title.png is the same with stones on it; the game draws its own).
title = Image.open(ART / "title-bare.png").convert("RGB"); title.save(RES / "title.webp", "WEBP", quality=86, method=6); print("title:", title.size, (RES / "title.webp").stat().st_size // 1024, "KB")
# The board fills its picture: it is only made smaller.
board = Image.open(ART / "board.png").convert("RGB").resize((900, 900), Image.LANCZOS); board.save(RES / "board.webp", "WEBP", quality=88, method=6); print("board:", board.size, (RES / "board.webp").stat().st_size // 1024, "KB")
if "--preview" in sys.argv:
    # Everything laid on a light and on a dark ground, to see the cut edges.
    sheet = Image.new("RGB", (1200, 1100), "#2B5F48"); sheet.paste(Image.open(RES / "board.webp").resize((520, 520)), (240, 0))
    for x in (10, 580):
        y = 20
        for im in made: sheet.paste(im, (x, y), im); y += im.height + 20
    sheet.save(sys.argv[sys.argv.index("--preview") + 1])
