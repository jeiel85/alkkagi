"""Turns the drawn pictures in art/new/ into the game's pictures in assets/gfx/.

python tools/art.py [--sheet preview.jpg] [--stand-in]
Things are drawn on flat magenta: that is taken away, with its tint in the soft edges. A sheet holds six things in 3 columns and 2 rows; each is cut to itself.
--stand-in: plain shapes take the place of drawings that do not exist yet, to try the game out (never for a release: bundleRelease stops at the mark it leaves, assets/gfx/stand-in.txt).
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy.ndimage import binary_dilation, gaussian_filter, label
ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art/new"; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); made = []; missing = []

def clear(name):
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32); ground = np.median(rgb[:6].reshape(-1, 3), axis=0)
    # How magenta a place is: red and blue both well over green.
    pink = np.clip((np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]) / max(1.0, min(ground[0], ground[2]) - ground[1]), 0, 1); a = 1 - np.clip((pink - .3) / .5, 0, 1)
    out = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .08), 0, 255)
    edge = binary_dilation(a < .98, iterations=2); spill = np.maximum(0, np.minimum(out[..., 0], out[..., 2]) - out[..., 1]) * edge; out[..., 0] -= spill * .8; out[..., 2] -= spill
    a[a < .05] = 0; return np.dstack([out, a * 255]).astype(np.uint8)
def save(im, name): im.save(OUT / f"{name}.png", optimize=True); made.append((name, im.size, (OUT / f"{name}.png").stat().st_size // 1024))
def cells(sheet):
    px = clear(sheet); h, w = px.shape[:2]; solid = px[..., 3] > 40; marks, n = label(solid); sizes = np.bincount(marks.ravel()); ys, xs = np.indices(solid.shape); cut = []
    middle = {k: (xs[marks == k].mean(), ys[marks == k].mean()) for k in range(1, n + 1) if sizes[k] > 60}
    for k in range(6):
        mine = [m for m, (x, y) in middle.items() if int(x * 3 / w) == k % 3 and int(y * 2 / h) == k // 3]; keep = np.isin(marks, mine); q = px.copy(); q[~keep] = 0; yy, xx = np.where(keep)
        cut.append(Image.fromarray(q, "RGBA").crop((int(xx.min()) - 1, int(yy.min()) - 1, int(xx.max()) + 2, int(yy.max()) + 2)))
    return cut
def smaller(c, size): f = size / max(c.size); return c.resize((max(1, round(c.width * f)), max(1, round(c.height * f))), Image.LANCZOS)
def six(sheet, names, size):
    """The six things of a sheet, each to its longest side."""
    for c, name in zip(cells(sheet), names): save(smaller(c, size), name)
def several(sheet, names, size):
    """One thing, or two side by side."""
    q = clear(sheet); w = q.shape[1] // len(names)
    for k, name in enumerate(names): c = q[:, k * w:(k + 1) * w]; yy, xx = np.where(c[..., 3] > 40); save(smaller(Image.fromarray(c[yy.min():yy.max() + 1, xx.min():xx.max() + 1], "RGBA"), size), name)

INK = [(214, 92, 70), (232, 176, 60), (92, 150, 104), (74, 120, 176), (150, 112, 82), (226, 214, 190)]
def plain(name, w, h, k, word=""):
    """A stand-in: a round shape with a word on it."""
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0)); d = ImageDraw.Draw(im); d.ellipse((3, 3, w - 4, h - 4), fill=INK[k % 6], outline=(40, 34, 40), width=8); d.text((w / 2, h * .8), word, (30, 26, 32), ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), max(14, h // 7)), anchor="mm"); save(im, name)
def have(n): e = (ART / f"{n}.png").exists(); (None if e else missing.append(n)); return e

# A sheet: its name, what is on it, how long the longest side of each is to be, whether all are made smaller by one measure.
SHEETS = [("things1", ["eraser", "button", "cap", "sharpener", "clock", "garlic"], 340), ("things2", ["clove", "ice", "tomato", "lid", "kettle", "nut"], 340), ("things3", ["spring", "magnet", "battery", "lock", "coin", "pebble"], 340), ("things4", ["yakgwa", "thimble", "iron", "block0", "block1", "block2"], 340),
          ("stones", [f"stone{k}" for k in range(6)], 260), ("hands", ["fist", "hand"], 620), ("tricks1", [f"trick{k}" for k in range(6)], 240), ("tricks2", [f"trick{k}" for k in range(6, 12)], 240), ("tricks3", ["trick12", "trick13", "gear0", "gear1", "gear2", "gear3"], 240), ("purse", ["gear4"], 240)]
for sheet, names, size in SHEETS:
    if have(sheet):
        if len(names) == 6: six(sheet, names, size)
        else: several(sheet, names, size)
if have("key-a"): save(Image.open(ART / "key-a.png").convert("RGB"), "title")
for k in range(4):
    if have(f"desk{k}"): save(Image.open(ART / f"desk{k}.png").convert("RGB").resize((1024, 1536), Image.LANCZOS), f"desk{k}")
    if have(f"floor{k}"): save(Image.open(ART / f"floor{k}.png").convert("RGB").filter(ImageFilter.GaussianBlur(5)).resize((600, 900), Image.LANCZOS), f"floor{k}")
mark = OUT / "stand-in.txt"; mark.unlink(missing_ok=True)
if missing: print("not drawn yet:", ", ".join(missing))
if missing and "--stand-in" in sys.argv:
    rng = np.random.default_rng(2)
    def flat(name, w, h, a, b, grain=0.0):
        g = np.linspace(0, 1, h)[:, None, None]; q = np.broadcast_to(np.array(a) * (1 - g) + np.array(b) * g, (h, w, 3)).copy(); q += gaussian_filter(rng.standard_normal((h, w)), (60, 1.5))[..., None] * grain; Image.fromarray(q.clip(0, 255).astype(np.uint8), "RGB").save(OUT / f"{name}.png")
    if "key-a" in missing: flat("title", 1024, 1536, (196, 140, 90), (120, 74, 44), 200)
    for k, (c, f) in enumerate((((214, 160, 104), (120, 132, 140)), ((226, 190, 140), (190, 184, 170)), ((150, 112, 80), (92, 90, 92)), ((120, 52, 36), (206, 176, 120)))):
        if f"desk{k}" in missing: flat(f"desk{k}", 600, 900, c, tuple(int(v * .86) for v in c), 260)
        if f"floor{k}" in missing: flat(f"floor{k}", 300, 450, f, tuple(int(v * .8) for v in f))
    for sheet, names, size in SHEETS:
        if sheet in missing:
            for k, n in enumerate(names): plain(n, size, size, k, n)
    mark.write_text("Some pictures are stand-ins: " + ", ".join(missing) + "\n", newline="\n")
if missing and "--stand-in" not in sys.argv: mark.write_text("Not drawn yet: " + ", ".join(missing) + "\n", newline="\n"); print("NOT DRAWN YET: " + ", ".join(missing))
print("\n".join(f"{n} {s} {k} KB" for n, s, k in made if "--stand-in" not in sys.argv))
if "--sheet" in sys.argv:
    W = 1600; board = Image.new("RGB", (W, 2400), (120, 120, 110)); x = y = row = 0
    for n in dict.fromkeys(m[0] for m in made):
        im = Image.open(OUT / f"{n}.png").convert("RGBA"); im.thumbnail((190, 190))
        if x + im.width > W: x = 0; y += row; row = 0
        board.paste(im, (x, y), im); x += im.width + 8; row = max(row, im.height + 8)
    board.crop((0, 0, W, y + row)).save(sys.argv[sys.argv.index("--sheet") + 1], quality=88)
