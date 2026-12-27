"""Draws everything that is not a photograph: strips of coloured paper for the buttons (nearly white, coloured in the game), a page from an exercise book, the torn strip at the top, masking tape, a sticky note, and the name of the game in polished stone.
Everything is worked out: fibres, torn edges, creases in the tape.

python tools/paper.py [plates|logo]
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, distance_transform_edt, gaussian_filter, map_coordinates
ROOT = Path(__file__).resolve().parent.parent; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); rng = np.random.default_rng(8)

def noise(h, w, s): a = gaussian_filter(rng.standard_normal((h, w)), s, mode="wrap"); return a / a.std()
def fibre(h, w): """The grain of paper: fine cloudiness with short threads in it."""; n = np.maximum(noise(h, w, (.6, 3.2)), noise(h, w, (3.2, .6))); return noise(h, w, 1.1) * .5 + noise(h, w, 6) * .4 + np.clip(n - 1.6, 0, 2) * .9
def rounded(w, h, r): im = Image.new("L", (w * 2, h * 2), 0); ImageDraw.Draw(im).rounded_rectangle((0, 0, w * 2 - 1, h * 2 - 1), r * 2, fill=255); return np.asarray(im.resize((w, h), Image.LANCZOS)) / 255
def save(rgb, a, name): rgb = np.repeat(rgb[..., None], 3, 2) if rgb.ndim == 2 else rgb; Image.fromarray(np.dstack([rgb.clip(0, 255), np.clip(a, 0, 1) * 255]).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True); print(name, (OUT / f"{name}.png").stat().st_size // 1024, "KB")
def shape(w, h, r, wobble, smooth):
    """A field cut out with scissors: its edge wanders a little. How far inside each point is."""
    y, x = np.mgrid[0:h, 0:w].astype(float); a = np.zeros((h, w)); a[8:-8, 8:-8] = rounded(w - 16, h - 16, r); a = map_coordinates(a, [y + noise(h, w, smooth) * wobble, x + noise(h, w, smooth) * wobble], order=1); return a, distance_transform_edt(a > .5)

def bar():
    w, h = 720, 168; a, d = shape(w, h, 12, 1.6, 34); y = np.mgrid[0:h, 0:w][0]; rim = np.exp(-((d - 3) / 2.2) ** 2); save(238 + fibre(h, w) * 4.2 + rim * 14 - 12 * y / h + 6, np.clip(a * 1.4 - .2, 0, 1), "bar")
def slab():
    """A page from an exercise book."""
    w, h = 720, 900; a, d = shape(w, h, 16, 1.5, 40); y, x = np.mgrid[0:h, 0:w].astype(float); tone = 243 + fibre(h, w) * 3.6 + np.exp(-((d - 3) / 2.2) ** 2) * 9 + noise(h, w, 90) * 1.6; rule = np.exp(-(((y - 70) % 52 - 26) / 1.1) ** 2) * (d > 14) * (y > 70); rgb = np.repeat(tone[..., None], 3, 2); rgb -= rule[..., None] * np.array([34, 22, 8.]); save(rgb, np.clip(a * 1.4 - .2, 0, 1), "slab")
def band():
    """The strip at the top: torn from the same book, so that its lower edge shows the white inside of the paper."""
    w, h = 1080, 300; y, x = np.mgrid[0:h, 0:w].astype(float); line = h - 26 + gaussian_filter(rng.standard_normal(w), 22, mode="wrap") * 60 + gaussian_filter(rng.standard_normal(w), 3, mode="wrap") * 5 + gaussian_filter(rng.standard_normal(w), 1) * 1.6
    inner = line - 7 - np.abs(gaussian_filter(rng.standard_normal(w), 5, mode="wrap")) * 26; torn = np.clip(line - y, 0, 1); face = np.clip(inner - y, 0, 1); f = fibre(h, w); rule = np.exp(-(((y - 20) % 58 - 29) / 1.2) ** 2)
    rgb = np.array([255, 246, 222.]) + f[..., None] * 3.4 - rule[..., None] * np.array([70, 44, 14.]); white = np.array([255, 254, 250.]) + f[..., None] * 9 - 8; rgb = white * (1 - face[..., None]) + rgb * face[..., None]; shade = np.exp(-np.clip(y - line, 0, None) / 9) * (y > line) * .45; al = np.maximum(torn, shade); save(rgb * torn[..., None] + np.array([20, 14, 18.]) * (1 - torn[..., None]), al, "band")
def tape():
    """Masking tape: creased across, its ends torn off on a saw."""
    w, h = 900, 170; y, x = np.mgrid[0:h, 0:w].astype(float); crease = noise(h, w, (26, 1.1)); tooth = lambda s: 10 + 7 * np.abs((y / 13 + s) % 2 - 1) + noise(h, w, 9)[:, :1] * 1.5; a = np.clip(x - tooth(0), 0, 1) * np.clip(w - x - tooth(.6), 0, 1) * np.clip(y - 6, 0, 1) * np.clip(h - 6 - y, 0, 1); edge = np.minimum(y - 6, h - 6 - y); save(236 + crease * 6.5 + fibre(h, w) * 2.5 + np.exp(-(edge / 3) ** 2) * 10, a * (.93 + crease * .02), "tape")
def note():
    """A sticky note: glued at the top, lifting a little at its lower edge."""
    w, h = 900, 260; a, d = shape(w, h, 5, .5, 40); y, x = np.mgrid[0:h, 0:w].astype(float); u = y / h; tone = 244 + fibre(h, w) * 2.6 - 10 * np.exp(-((u - .1) / .1) ** 2) + 9 * np.exp(-((u - .84) / .08) ** 2) - 22 * np.clip((u - .9) / .1, 0, 1) ** 1.5; save(tone, np.clip(a * 1.4 - .2, 0, 1), "note")
def logo():
    """The name cut from polished stone as the stones of the board game are, black and white, stuck on a white label."""
    n = 760; im = Image.new("RGBA", (1700, 860), (0, 0, 0, 0)); STONE = {"black": ((38, 36, 44), (92, 92, 108)), "red": ((206, 44, 30), (255, 120, 84)), "white": ((236, 232, 220), (255, 255, 252))}; parts = []
    for ch, cx, cy, turn, size, kind in (("알", 360, 430, 7, 600, "black"), ("까", 850, 400, -4, 590, "red"), ("기", 1310, 440, 6, 590, "white")):
        font = ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), size); q = Image.new("L", (n, n), 0); b = font.getbbox(ch); ImageDraw.Draw(q).text(((n - b[0] - b[2]) / 2, (n - b[1] - b[3]) / 2), ch, 255, font); soft = gaussian_filter(np.asarray(q).astype(float) / 255, 5); core = soft > .5; d = distance_transform_edt(core)
        height = np.sqrt(np.clip(1 - (1 - np.minimum(d, 34) / 34) ** 2, 0, 1)) * 26; height = gaussian_filter(height, 2.2); gy, gx = np.gradient(height); nz = 1 / np.sqrt(1 + gx ** 2 + gy ** 2); nx, ny = -gx * nz, -gy * nz; lx, ly, lz = -.48, -.62, .62; diff = np.clip(nx * lx + ny * ly + nz * lz, 0, 1); hx, hy, hz = np.array([lx, ly, lz + 1]) / np.linalg.norm([lx, ly, lz + 1]); spec = np.clip(nx * hx + ny * hy + nz * hz, 0, 1)
        a, c = (np.array(v, float) for v in STONE[kind]); base = a * (.42 + .72 * diff[..., None]) + (c - a) * (np.clip(-ny, 0, 1) ** 2 * .35)[..., None]; base += (noise(n, n, 2) * 2 + noise(n, n, 26) * (3 if kind == "white" else 2))[..., None]; shine = (spec ** 60 * .95 + spec ** 14 * .16)[..., None]; rgb = base * (1 - shine) + 255 * shine; bounce = np.clip(ny, 0, 1)[..., None] ** 2; rgb += bounce * np.array([70, 58, 44.]) * (.5 if kind == "white" else .8)
        al = np.clip((soft - .5) * 9 + .5, 0, 1); parts.append((Image.fromarray(np.dstack([rgb.clip(0, 255), al * 255]).astype(np.uint8), "RGBA").rotate(turn, Image.BICUBIC), cx - n // 2, cy - n // 2))
    whole = Image.new("L", im.size, 0)
    for p, x, y in parts: whole.paste(255, (x, y), p.split()[3])
    d = distance_transform_edt(np.asarray(whole) < 128); h, w = d.shape; label = np.clip(34 - d + noise(h, w, 14) * .8, 0, 1); shadow = np.clip(gaussian_filter(np.roll(label, (20, 9), (0, 1)), 13) * .62, 0, 1)
    paper = np.array([255, 252, 243.]) + fibre(h, w)[..., None] * 2.6 - np.exp(-((34 - d) / 2.4) ** 2)[..., None] * 16; close = np.exp(-np.clip(d, 0, None) / 6)[..., None] * .30; paper *= 1 - close * (d > 0)[..., None]; al = np.maximum(label, shadow); im = Image.fromarray(np.dstack([(paper * label[..., None]).clip(0, 255), al * 255]).astype(np.uint8), "RGBA")
    for p, x, y in parts: q = Image.new("RGBA", im.size, (0, 0, 0, 0)); q.paste(p, (x, y)); im.alpha_composite(q)
    im = im.crop(im.getbbox()); im.thumbnail((1250, 640), Image.LANCZOS); im.save(OUT / "logo.png", optimize=True); print("logo", im.size, (OUT / "logo.png").stat().st_size // 1024, "KB")

if __name__ == "__main__":
    only = sys.argv[1:]
    if not only or "plates" in only: bar(); slab(); band(); tape(); note()
    if not only or "logo" in only: logo()
