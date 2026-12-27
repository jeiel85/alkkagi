"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: stones, rubber, tin and glass that meet, a rubber band, a fist on a desk, and a small classroom band (marimba, plucked strings, whistling, claps) are worked out here.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(3)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, order=2):
    lo = max(lo, 20); hi = min(hi, R / 2 - 200); return sosfilt(butter(order, [lo, hi], "band", fs=R, output="sos"), x)
def low(x, f, order=2): return sosfilt(butter(order, f, "low", fs=R, output="sos"), x)
def high(x, f, order=2): return sosfilt(butter(order, f, "high", fs=R, output="sos"), x)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.5, wet=.25, tone=3500):
    ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def grains(s, count, lo, hi, k, shape=lambda u: 1):
    """Many tiny clicks: thick at first, then thinning out."""
    out = np.zeros(int(R * s))
    for _ in range(count):
        u = rng.random() ** 1.8; at = int(u * s * R * .9); f = rng.uniform(lo, hi); d = rng.uniform(.01, .05); g = np.sin(2 * np.pi * f * t(d) + rng.random() * 6) * decay(d, k / d, .0004) * rng.uniform(.3, 1) * shape(u); end = min(len(out), at + len(g)); out[at:end] += g[:end - at]
    return out
def boom(f0, f1, s, k): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * 14); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .003)
def pluck(f, s, bright=.5, damp=.996):
    """A string, plucked (Karplus and Strong)."""
    n = int(R / f); buf = low(rng.uniform(-1, 1, n), 800 + bright * 7000); out = np.empty(int(R * s)); prev = 0.0
    whole = len(out) // n + 1; line = buf.copy(); parts = []
    for _ in range(whole): parts.append(line); line = damp * .5 * (line + np.roll(line, 1))
    return np.concatenate(parts)[:len(out)] * np.minimum(1, t(s)[:len(out)] / .001)
def bar(f, s, k=7): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-k * x) + .35 * np.sin(2 * np.pi * f * 3.93 * x) * np.exp(-k * 3 * x) + .1 * np.sin(2 * np.pi * f * 9.2 * x) * np.exp(-k * 7 * x)) * np.minimum(1, x / .0015)
def hz(n): return 440 * 2 ** ((n - 69) / 12)

def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(len(x), 900); x[-n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.05), -1, 1) * 32000).astype("<i2").tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {len(x) / R:5.2f} s {path.stat().st_size // 1024:4} KB")

def bell(f, s=1.0, hard=.6): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-3.6 * x) + hard * .45 * np.sin(2 * np.pi * f * 2.76 * x) * np.exp(-8 * x) + hard * .3 * np.sin(2 * np.pi * f * 5.4 * x) * np.exp(-19 * x)) * np.minimum(1, x / .001) * np.minimum(1, (s - x) / .02).clip(0, 1)
def smack(hard=1.0, deep=1.0):
    """Something flat dropped on wood: the crack, the air under it, the wood."""
    s = .24; return mix((0, high(noise(.02), 2600) * decay(.02, 190, .0002), 1.1 * hard), (0, band(noise(.07), 700, 3600) * decay(.07, 60, .0004), .9), (.001, boom(210 * deep, 84 * deep, s, 24), .9), (.004, bar(330 * deep, .12, 34), .35))
def wood(f=900, s=.12, k=38, hollow=.5): x = t(s); return mix((0, np.sin(2 * np.pi * f * x) * np.exp(-k * x) + hollow * np.sin(2 * np.pi * f * 1.47 * x) * np.exp(-k * 1.6 * x) + .3 * np.sin(2 * np.pi * f * 2.9 * x) * np.exp(-k * 3 * x), 1), (0, band(noise(.012), 1500, 7000) * decay(.012, 260, .0002), .6))
def clack(f=1.0): return mix((0, wood(1150 * f, .14, 34), .8), (.003, wood(760 * f, .16, 30), .6), (.0, low(noise(.09), 900) * decay(.09, 50, .001), .5))
def coin(f=1.0, s=.34): x = t(s); return (np.sin(2 * np.pi * 2480 * f * x) * np.exp(-13 * x) + .6 * np.sin(2 * np.pi * 3710 * f * x) * np.exp(-17 * x) + .4 * np.sin(2 * np.pi * 5920 * f * x) * np.exp(-26 * x)) * np.minimum(1, x / .0006)
def whoosh(s, lo, hi): x = np.linspace(0, 1, int(R * s)); return (band(noise(s), lo, hi)) * np.sin(np.pi * x) ** 1.6
def iron(f=1.0, s=.3, k=16): """Cast iron touched with a hook: short, dull, many tones."""; x = t(s); return sum(a * np.sin(2 * np.pi * h * f * x + a * 5) * np.exp(-k * d * x) for h, a, d in ((612, 1, 1), (1011, .8, 1.3), (1690, .7, 1.7), (2470, .5, 2.2), (3820, .35, 3), (5230, .2, 4))) * np.minimum(1, x / .0006)
def voice(freq, s, form, breath=.08):
    """A throat: a buzzing tone through formants that move. `freq`, `form`: values over the length."""
    n = int(R * s); at = np.linspace(0, 1, n); f = np.interp(at, np.linspace(0, 1, len(freq)), freq); p = 2 * np.pi * np.cumsum(f) / R; y = sum(np.sin(h * p) / h ** .75 for h in range(1, 16)); y += noise(s)[:n] * breath * 4; out = np.zeros(n)
    for w, up in ((1, 1), (.6, 2.1)):
        for i, u in enumerate(form): out += band(y, u * up * .82, u * up * 1.2) * np.clip(1 - abs(at * (len(form) - 1) - i), 0, 1) * w
    return out * np.minimum(1, at / .08) * np.minimum(1, (1 - at) / .25)
def tone(n, s, kind="box", soft=1.0):
    """accordion ("box"): two reeds a little apart, bellows; clarinet ("clar"): odd partials, breath."""
    x = t(s); f = hz(n); env = np.minimum(1, x / (.035 if kind == "box" else .03)) * np.minimum(1, (s - x) / .05).clip(0, 1)
    if kind == "box": y = sum(np.sin(2 * np.pi * f * d * h * x + h) / h ** 1.05 for d in (.9972, 1.0031) for h in range(1, 12)); y = low(y, 3400) * (1 + .05 * np.sin(2 * np.pi * 5.6 * x)); return y * env * .5 * soft
    v = .22 * np.minimum(1, np.maximum(0, x - .18) / .25) * np.sin(2 * np.pi * 5.1 * x); p = 2 * np.pi * np.cumsum(f * 2 ** (v / 12)) / R; return (sum(a * np.sin(h * p) for h, a in ((1, 1), (2, .06), (3, .42), (5, .2), (7, .09), (9, .04))) + band(noise(s), 1500, 5000) * .03) * env * soft
def bass(n, s=.5): return low(pluck(hz(n), s, .22, .994), 900) * np.exp(-3.2 * t(s)) + boom(hz(n) * 1.5, hz(n), s, 7) * .55
def chop(ns, s=.13): return mix(*[(i * .006, pluck(hz(n), s, .55, .985) * decay(s, 16, .001), .5) for i, n in enumerate(ns)])
def brush(s=.16, k=17, g=1.0): return band(noise(s), 2200, 9500) * decay(s, k, .012) * g
def handbell(f=1560, s=1.1): return mix((0, bell(f, s, .5), .7), (.09, bell(f, s - .1, .5), .45), (.18, bell(f, s - .2, .5), .3))

def ring(freqs, s, k): x = t(s); return sum(a * np.sin(2 * np.pi * f * x + a * 3) * np.exp(-d * k * x) for f, a, d in freqs) * np.minimum(1, x / .0005)
def stone(f=1.0):
    """Two polished stones on a wooden board: a hard bright click, the board answers."""
    return mix((0, ring(((2350 * f, 1, 1), (3610 * f, .7, 1.2), (5480 * f, .5, 1.7), (7900 * f, .25, 2.4)), .10, 62), .8), (0, high(noise(.006), 3000), .5), (.001, wood(620 * f, .12, 44, .6), .55))
def glide(f0, f1, s, shape=1.0): x = np.linspace(0, 1, int(R * s)); f = f0 * (f1 / f0) ** (x ** shape); return np.sin(2 * np.pi * np.cumsum(f) / R)
def swell(s, up=.1, down=.3): x = np.linspace(0, 1, int(R * s)); return np.minimum(1, x / up) * np.minimum(1, (1 - x) / down)
def clap(g=1.0): return mix(*[(d, band(noise(.05), 900, 5200) * decay(.05, 80, .0004), a * g) for d, a in ((0, .5), (.011, .6), (.021, 1.0))])
def whistle(n, s): x = t(s); v = .16 * np.minimum(1, np.maximum(0, x - .12) / .2) * np.sin(2 * np.pi * 5.6 * x); f = hz(n) * 2 ** ((v - .5 * np.exp(-x * 40)) / 12); p = 2 * np.pi * np.cumsum(f) / R; return (np.sin(p) + .06 * np.sin(2 * p) + band(noise(s), 1500, 6000) * .05) * np.minimum(1, x / .03) * np.minimum(1, (s - x) / .06).clip(0, 1)

S = {}
S["flick"] = lambda: (mix((0, high(noise(.012), 2600) * decay(.012, 240, .0002), 1.0), (.002, wood(1500, .05, 90), .6), (.004, stone(1.1), .5), (.01, whoosh(.2, 900, 4200), .45)), .75)
S["clack"] = lambda: (stone(1.0), .8)
S["rubber"] = lambda: (mix((0, boom(210, 105, .14, 30), 1), (0, low(noise(.05), 900) * decay(.05, 70, .001), .7), (.004, wood(380, .08, 55), .3)), .8)
S["soft"] = lambda: (mix((0, low(noise(.12), 620) * decay(.12, 34, .004), 1), (.01, band(noise(.09), 500, 1900) * decay(.09, 45, .006), .45), (0, boom(150, 80, .12, 30), .6)), .75)
S["glass"] = lambda: (ring(((2780, 1, 1), (4390, .8, 1.2), (6120, .5, 1.6), (8840, .3, 2.2)), .42, 11), .6)
S["spring"] = lambda: (mix((0, sum(np.sin(h * 2 * np.pi * np.cumsum(190 * (1 + .5 * np.sin(2 * np.pi * 21 * t(.55)) * np.exp(-5 * t(.55)))) / R) / h for h in (1, 2, 3, 5)) * decay(.55, 7, .002), .8), (0, coin(.7, .2), .3)), .7)
S["metal"] = lambda: (mix((0, ring(((1480, 1, 1), (2310, .8, 1.1), (3720, .6, 1.5), (5650, .4, 2)), .3, 15), .8), (0, high(noise(.006), 3000), .4), (.001, wood(540, .1, 50), .4)), .7)
S["iron"] = lambda: (mix((0, iron(.8, .5, 9), .8), (0, boom(170, 90, .16, 22), .7)), .85)
S["block"] = lambda: (mix((0, wood(300, .18, 26, .8), .9), (0, boom(130, 70, .16, 22), .7)), .75)
S["fall"] = lambda: (mix((0, glide(1560, 420, .62, .8) * swell(.62, .06, .5), .6), (.0, whoosh(.5, 500, 2400), .3)), .42)
S["oops"] = lambda: (room(voice([520, 660, 470, 250], .5, [700, 1300, 900, 500]), .3, .15), .6)
S["land"] = lambda: (room(mix((0, boom(140, 62, .2, 18), 1), (0, low(noise(.08), 700) * decay(.08, 40, .002), .7), (.09, boom(130, 70, .1, 30), .3)), .45, .4, 1400), .6)
S["got"] = lambda: (mix((0, bar(1047, .4, 10), .6), (.045, bar(1568, .45, 9), .55)), .55)
S["band"] = lambda: (mix((0, sum(np.sin(h * 2 * np.pi * np.cumsum(hz(45) * (1 + .35 * np.exp(-9 * t(.42)))) / R + h) / h ** .8 for h in range(1, 9)) * decay(.42, 8, .002), .7), (0, high(noise(.02), 1800) * decay(.02, 120, .0004), .6)), .7)
S["boom"] = lambda: (room(mix((0, boom(170, 36, .8, 5.5), 1.2), (0, low(noise(.7), 1500) * decay(.7, 7, .002), .9), (0, high(noise(.04), 2200) * decay(.04, 70, .0003), .8), (.05, grains(.6, 60, 900, 5000, 7), .35)), .6, .25), .95)
S["zap"] = lambda: (mix((0, band(noise(.26), 1800, 9000) * (np.sin(2 * np.pi * 97 * t(.26)) > .1) * decay(.26, 9, .001), .9), (0, np.sign(glide(2400, 300, .2)) * decay(.2, 12, .001), .22)), .55)
S["grunt"] = lambda: (voice([210, 330, 250], .2, [520, 1050, 700], .3), .6)
S["alarm"] = lambda: (mix(*[(k * .045, bell((1980, 2310)[k % 2], .4, .9), .5) for k in range(14)], *[(k * .045, wood(1500, .03, 110), .4) for k in range(14)]), .8)
S["magnet"] = lambda: (mix((0, sum(glide(70 * h, 170 * h, .6) / h for h in (1, 2, 3, 4)) * (1 + .6 * np.sin(2 * np.pi * 13 * t(.6))) * swell(.6, .15, .3), .7)), .6)
S["pop"] = lambda: (mix((0, glide(280, 980, .09, .7) * swell(.09, .08, .4), .9), (.05, wood(900, .05, 70), .3)), .55)
S["again"] = lambda: (room(mix(*[(k * .075, bar(hz(n), .5, 7), .5) for k, n in enumerate((72, 76, 79, 84, 88))], (.30, clap(), .6), (.0, bass(48, .4), .6)), .35, .18), .85)
S["bang"] = lambda: (room(mix((0, boom(120, 34, .8, 6), 1.4), (0, smack(1.2, .6), 1.0), (0, low(noise(.4), 900) * decay(.4, 11, .001), .8), *[(.10 + rng.random() ** 1.6 * .5, stone(rng.uniform(.7, 1.2)), .22) for _ in range(12)], *[(.12 + rng.random() * .3, iron(rng.uniform(.8, 1.5), .2, 24), .10) for _ in range(4)]), .5, .22), .98)
S["whoosh"] = lambda: (whoosh(.32, 180, 1700), .7)
S["full"] = lambda: (room(mix(*[(k * .06, bar(hz(n), .4, 9), .45) for k, n in enumerate((60, 64, 67, 72))], *[(k * .06, boom(150 + 25 * k, 80, .1, 30), .6) for k in range(4)], (.24, bell(1568, .7, .4), .4)), .3, .15), .75)
S["won"] = lambda: (room(mix(*[(a, bar(hz(n), .7, 6), .42) for a, n in ((0, 72), (.13, 76), (.26, 79), (.39, 84), (.65, 81), (.78, 84), (.78, 88), (.78, 79))], *[(a, whistle(n, d), .22) for a, n, d in ((0, 84, .12), (.13, 88, .12), (.26, 91, .12), (.39, 96, .24), (.65, 93, .12), (.78, 96, .7))], (0, bass(48, .4), .8), (.39, bass(53, .4), .8), (.78, bass(48, .9), 1), *[(a, clap(), .5) for a in (.39, .65, .78)]), .5, .2), .92)
S["lost"] = lambda: (room(mix(*[(a, tone(n, d, "clar"), .5) for a, n, d in ((0, 67, .24), (.28, 66, .24), (.56, 65, .24), (.84, 64, .9))], (.84, bass(36, 1), .8), (1.2, stone(.8), .3), (1.36, stone(.75), .22), (1.47, stone(.7), .16)), .7, .25), .75)
S["over"] = lambda: (room(mix(*[(a, bar(hz(n), .9, 5), .4) for a, n in ((0, 60), (.18, 64), (.36, 67), (.54, 72), (.54, 76))], (0, bass(48, .6), .7), (.54, bass(36, 1.1), .8), (.54, clap(), .4)), .6, .22), .75)
S["part"] = lambda: (mix((0, band(noise(.13), 1800, 8000) * np.linspace(.2, 1, int(R * .13)) ** 2, .5), (.12, wood(480, .1, 40), .5), (.13, bar(1047, .4, 8), .4), (.2, bar(1568, .6, 7), .45)), .65)
S["wrong"] = lambda: (mix((0, wood(240, .14, 26, .9), .9), (.1, wood(200, .16, 24, .9), .8)), .55)
S["button"] = lambda: (mix((0, wood(820, .07, 60), .8), (0, high(noise(.008), 2500), .3)), .5)
S["tick"] = lambda: (mix((0, wood(1500, .05, 80, .3), .8), (0, high(noise(.004), 3500), .3)), .4)
S["coin"] = lambda: (mix((0, coin(1.0), .7), (.05, coin(1.2), .7), (.11, coin(.9), .5)), .7)

def band_(slow):
    """The classroom band, in F. While playing: a bouncing walk, plucked bass, marimba and whistling taking turns, claps on two and four, a ruler for a drum. At the title: the same tune half asleep, a music box and a guitar."""
    global rng; rng = np.random.default_rng(4 if slow else 9); beat = 60 / (84 if slow else 126); per = 4; bars = 16; total = int(R * beat * per * bars); out = np.zeros(total + R * 4)
    def at(bar_, b, x, g):
        if b % 1 == .5: b += .11      # (swing)
        i = max(0, int(((bar_ * per + b) * beat + rng.normal(0, .003)) * R)); out[i:i + len(x)] += x[:len(out) - i] * g * rng.uniform(.93, 1.06)
    F = (41, (60, 65, 69)); Dm = (38, (62, 65, 69)); Bb = (46, (58, 62, 65)); C7 = (36, (58, 64, 67)); Gm = (43, (58, 62, 67)); Am = (45, (60, 64, 69)); A7 = (45, (61, 64, 67)); chords = [F, Dm, Bb, C7, F, A7, Dm, C7, Bb, C7, Am, Dm, Gm, C7, F, C7]
    T = [[(0, 72, .5), (.5, 77, .5), (1, 81, 1), (2, 79, .5), (2.5, 77, .5), (3, 74, 1)], [(0, 77, 1), (1, 74, .5), (1.5, 72, .5), (2, 69, 1.8)], [(0, 70, .5), (.5, 74, .5), (1, 77, 1), (2, 79, .5), (2.5, 77, .5), (3, 74, 1)], [(0, 76, 1), (1, 72, .5), (1.5, 74, .5), (2, 76, .5), (2.5, 79, 1.2)], [(0, 81, .5), (.5, 81, .5), (1, 84, 1), (2, 81, .5), (2.5, 79, .5), (3, 77, 1)], [(0, 76, .5), (.5, 79, .5), (1, 81, .5), (1.5, 79, .5), (2, 73, 1.6)], [(0, 74, .5), (.5, 77, .5), (1, 81, 1), (2, 77, .5), (2.5, 74, .5), (3, 69, 1)], [(0, 72, .5), (.5, 74, .5), (1, 76, .5), (1.5, 77, .5), (2, 79, 1.6)],
         [(0, 82, 1), (1, 81, .5), (1.5, 79, .5), (2, 77, 1), (3, 74, 1)], [(0, 79, 1), (1, 77, .5), (1.5, 76, .5), (2, 72, 1.6)], [(0, 81, 1), (1, 79, .5), (1.5, 76, .5), (2, 72, 1), (3, 76, 1)], [(0, 77, .5), (.5, 76, .5), (1, 74, 2.4)], [(0, 70, .5), (.5, 74, .5), (1, 79, 1), (2, 82, .5), (2.5, 81, .5), (3, 79, 1)], [(0, 84, .5), (.5, 82, .5), (1, 79, .5), (1.5, 76, .5), (2, 72, .5), (2.5, 76, 1)], [(0, 77, 1), (1, 81, .5), (1.5, 84, .5), (2, 89, 1.6)], [(0, 84, .5), (.5, 82, .5), (1, 79, .5), (1.5, 76, .5), (2, 72, 1)]]
    for b in range(bars):
        root, ch = chords[b]
        if slow:
            at(b, 0, bass(root if root > 39 else root + 12, 1.4), .40); [at(b, .5 * k, pluck(hz(n), 1.4, .35, .997) * decay(1.4, 2.4, .002), .13) for k, n in enumerate((ch[0], ch[1], ch[2], ch[1], ch[0], ch[1], ch[2], ch[1]))]
            for q, n, d in T[b]: at(b, q, bell(hz(n + 12), 1.2, .22), .11 if b < 8 else .06); (b >= 8) and at(b, q, whistle(n, beat * d * .95), .12)
        else:
            walk = (root, ch[1] - 24 if ch[1] - 24 > 34 else ch[1] - 12, root + 7 if root < 44 else root - 5, ch[2] - 24 if ch[2] - 24 > 34 else ch[2] - 12); [at(b, q, bass(n, .36), .58 if q % 2 == 0 else .46) for q, n in enumerate(walk)]
            [at(b, q, mix(*[(i * .005, pluck(hz(n), .16, .5, .985) * decay(.16, 15, .001), .5) for i, n in enumerate(ch)]), .24) for q in (.5, 1.5, 2.5, 3.5)]; at(b, 0, boom(120, 55, .18, 17), .42); at(b, 2, boom(115, 55, .18, 18), .32); [at(b, q, clap(), .16) for q in (1, 3)]; [at(b, q, brush(.07, 45), g) for q, g in ((0, .10), (.5, .07), (1, .09), (1.5, .07), (2, .10), (2.5, .07), (3, .09), (3.5, .08))]
            lead = b // 4 % 2
            for q, n, d in T[b]: at(b, q, bar(hz(n), .5, 6.5), .26 if lead == 0 else .10); (lead == 1) and at(b, q, whistle(n + (0 if n > 76 else 12), beat * d * .92), .15); (b >= 8 and lead == 0) and at(b, q, bar(hz(n - (3 if n % 12 in (0, 5, 7, 10) else 4)), .4, 8), .10)
            if b % 4 == 3: [at(b, 3 + k * .25, wood(700 + 170 * k, .06, 55), .16) for k in range(4)]
            if b % 8 == 7: at(b, 3.5, S["spring"]()[0], .10)
    ir = low(noise(.5) * np.exp(-9 * t(.5)), 4200); ir /= np.sqrt((ir ** 2).sum()); out = out + fftconvolve(out, ir)[:len(out)] * (.26 if slow else .13); loop = out[:total].copy(); tail = out[total:]; m = min(len(tail), len(loop)); loop[:m] += tail[:m]; return loop
S["room"] = lambda: (band_(True), .6, True, 3)
S["play"] = lambda: (band_(False), .62, True, 3)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or S: x, peak, *more = S[name](); save(name, x, peak, *more)
