"""Plays the game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder>
A flick is `input swipe` from one of my stones, back from where it is to go, and let go. The game is read from what the screen tells a screen reader
("알까기 판: 내 돌 5, 상대 돌 4, 내 차례", and each stone where it stands) and from the app's own save.
The script does not know how a flick will end (that depends on the pixels the emulator really touches and on the computer's hand):
it checks that the screen and the save agree, that turns pass, and that a game comes to an end and is counted.
"""
import math, re, subprocess, sys, time
from pathlib import Path

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3])
PKG = "com.jeiel85.alkkagi.debug"
ENDS = ("이겼어요", "졌어요", "비겼어요")
OUT.mkdir(parents=True, exist_ok=True)

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true") if PKG.endswith(".debug") else ""
def screen(tries=3):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the game: it is told to wait, and the screen is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m or not tries: return xml
    x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1)
    return screen(tries - 1)
def tap(p): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(.6)
def check(ok, what, seconds=8):
    """ok may be a function: it is then asked again for a few seconds. Stones take a moment to stop and the computer takes its time."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.5); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        shot("failed"); xml = screen(); (OUT / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", re.findall(r'(?:text|content-desc)="([^"]+)"', xml)[:40], "| saved:", kept(), record(), flush=True)
        raise SystemExit(what)
def box(words, xml=None):
    """Where the thing on the screen is that says exactly these words, or None."""
    m = re.search(rf'(?:text|content-desc)="{re.escape(words)}"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml or screen())
    return tuple(int(m[k]) for k in (1, 2, 3, 4)) if m else None
def find(words, xml=None):
    b = box(words, xml); return ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2) if b else None
def said(xml=None): return re.findall(r'(?:text|content-desc)="([^"]+)"', xml or screen())
def table(xml=None):
    """The game as the screen tells it: stones left on each side, what is going on, where the play area is, and where each stone stands (the middle of it)."""
    xml = xml or screen()
    m = re.search(r'content-desc="알까기 판: 내 돌 (\d+), 상대 돌 (\d+), ([^"]+)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m: return None
    def stones(whose):
        return [((int(s[2]) + int(s[4])) / 2, (int(s[3]) + int(s[5])) / 2, int(s[4]) - int(s[2])) for s in re.finditer(rf'content-desc="{whose} (\d+)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)]
    return {"mine": int(m[1]), "theirs": int(m[2]), "is": m[3], "box": tuple(int(m[k]) for k in (4, 5, 6, 7)), "my": stones("내 돌"), "their": stones("상대 돌")}
def kept():
    """The board as last written down: whose turn, and how many stones each side has on it. A game that is over, or never begun, has nothing written."""
    m = re.search(r'name="board">([^<]*)<', save())
    if not m or not m[1].startswith("1;"): return None
    p = m[1].split(";"); places = p[2].split(",")
    return {"turn": int(p[1]), "mine": sum(1 for v in places[:5] if v != "-"), "theirs": sum(1 for v in places[5:] if v != "-"), "raw": m[1]}
def record():
    m = re.search(r'name="record">([^<]*)<', save()); p = (m[1] if m else "1;2;0;0;0").split(";")
    return {"level": int(p[1]), "won": int(p[2]), "lost": int(p[3]), "drawn": int(p[4])}
def sound(): return (re.search(r'name="sound" value="(\w+)"', save()) or [0, "true"])[1]
def start(fresh=False):
    """Starts the game: as it was left, or `fresh` with nothing written down at all (the debug build only). Gives the screen as it came up."""
    sh(f"am force-stop {PKG}")
    if fresh: subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'rm -f shared_prefs/play.xml'"], check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.alkkagi.ui.MainActivity"); began = time.time(); xml = screen()
    while not table(xml):
        if time.time() - began > 40: check(False, "the game came up")
        xml = screen()
    return xml
def flick(stone, towards, strength=.7):
    """Pulls one of my stones back from a point and lets go. `strength` 1 is as hard as can be: a pull of 30 marks, a stone being 9.2 marks across."""
    x, y, across = stone; dx, dy = towards[0] - x, towards[1] - y; d = math.hypot(dx, dy) or 1; pull = strength * 30 * across / 9.2
    sh(f"input swipe {int(x)} {int(y)} {int(x - dx / d * pull)} {int(y - dy / d * pull)} 500")
def mine(seconds=40):
    """Waits for my turn or the end of the game, and gives the table then."""
    end = time.time() + seconds; t = table()
    while time.time() < end and not (t and (t["is"] == "내 차례" or t["is"] in ENDS)): time.sleep(.7); t = table()
    return t

adb("install", "-r", DEBUG)
sh("settings put global hide_error_dialogs 1")  # dialogs about other apps of the emulator would cover the game
sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3)
def settle(limit=90):
    """For a minute or so after the emulator says it is up it is still busy starting its own apps. The game is started once the processors are mostly idle."""
    def idle():
        try: a = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]; time.sleep(2); b = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]
        except (ValueError, subprocess.CalledProcessError): return None
        d = [y - x for x, y in zip(a, b)]; return d[3] / max(1, sum(d))
    began = time.time(); share = idle()
    while share is not None and share < .6 and time.time() - began < limit: time.sleep(3); share = idle()
    print("how busy the emulator is could not be read" if share is None else f"the emulator was {share:.0%} idle after {time.time() - began:.0f} s", flush=True)


# A new game: five stones a side, my turn, and a line that says what to do.
settle(); xml = start(fresh=True); shot("1-start"); t = table(xml); words = said(xml)
check(t["mine"] == t["theirs"] == 5 and t["is"] == "내 차례" and len(t["my"]) == 5 and len(t["their"]) == 5, f"five stones a side and my turn: {t}")
check(all(y > t["their"][0][1] for _, y, _ in t["my"]), "my stones are below theirs")
check(any("당겼다 놓으세요" in w for w in words) and "내 돌 5개" in words and "상대 돌 5개" in words and "상대 실력 2/5" in words, f"it says what to do, the stones left, and how steady the other hand is: {words}")
check(all(find(w, xml) for w in ("놀이 방법", "새 판", "소리 끄기")), "the three buttons are there")

# A pull too short is no flick. A real one sets the stones going, and then it is the other side's turn, and mine again.
s = t["my"][2]; sh(f"input swipe {int(s[0])} {int(s[1])} {int(s[0])} {int(s[1] + s[2] * .15)} 300"); time.sleep(1)
t2 = table(); check(t2["is"] == "내 차례" and kept() is None, "a pull too short to mean a flick does nothing")
# (What the screen says while stones move cannot be read reliably: the screen reader's view is only handed out once the screen has been quiet for a moment.
#  A flick is known by what it writes down: the board it leads to, with the other side's turn, the moment it is made.)
flick(t["my"][2], t["their"][2], .6)
check(lambda: kept() is not None or (table() or {}).get("is") in ENDS, f"my flick is written down at once, with what it leads to: {kept()}", 6); shot("2-flicked")
t = mine(); check(t and (t["is"] == "내 차례" or t["is"] in ENDS), f"the computer flicks, and it is my turn again: {t}")
if t["is"] == "내 차례":
    check(lambda: (lambda k: k and k["turn"] == 0 and (k["mine"], k["theirs"]) == (table()["mine"], table()["theirs"]))(kept()), f"what is written down agrees with the screen: {kept()}")
    check(not any("당겼다 놓으세요" in w for w in said()), "the line that says what to do is gone after a flick")
    # Closed and opened again, the game goes on from where it was.
    before = kept(); xml = start(); t = table(xml); check((t["mine"], t["theirs"], t["is"]) == (before["mine"], before["theirs"], "내 차례"), f"closed and opened again, it is the same game: {t}")

# The rules; the question before a new game in the middle of one.
tap(find("놀이 방법")); check(lambda: any("번갈아 튕겨요" in w for w in said()), "the rules open"); shot("3-rules"); tap(find("닫기")); check(lambda: not any("번갈아 튕겨요" in w for w in said()), "and close")
if (table() or {}).get("is") == "내 차례" and kept():
    tap(find("새 판")); check(lambda: "새 판을 시작할까요?" in said(), "a new game in the middle of one asks first"); shot("4-asking")
    tap(find("그만두기")); check(lambda: "새 판을 시작할까요?" not in said() and kept() is not None, "saying no keeps the game")
    tap(find("새 판")); check(lambda: "새 판을 시작할까요?" in said(), "it asks again"); sh("input keyevent 4"); check(lambda: "새 판을 시작할까요?" not in said() and table() is not None, "back says no too, and the game stays")

# A whole game: each turn, the first of my stones at the nearest of theirs. However it ends, it ends, and it is counted.
before = record(); turns = 0; t = mine()
while t and t["is"] == "내 차례" and turns < 60:
    a = t["my"][turns % len(t["my"])]; b = min(t["their"], key=lambda s: math.hypot(s[0] - a[0], s[1] - a[1])); flick(a, b, .75); turns += 1; time.sleep(1.5); t = mine()
check(t and t["is"] in ENDS, f"the game came to an end after {turns} of my flicks: {t}"); shot("5-over"); words = said()
after = record(); how = ENDS.index(t["is"])
check(lambda: (record()["won"] - before["won"], record()["lost"] - before["lost"], record()["drawn"] - before["drawn"]) == ((1, 0, 0), (0, 1, 0), (0, 0, 1))[how], f"the game is counted: {before} -> {record()}")
check(lambda: record()["level"] == max(1, min(5, before["level"] + (1, -1, 0)[how])) and kept() is None, f"the next hand is steadier after a win and shakier after a loss, and the board that is over is not kept: {record()}")
check(t["is"] in words and "한 판 더" in words and any(w.startswith("이긴 판") for w in words), f"the end says who won, how the games have gone, and offers another: {words}")
print("the game ended:", t["is"], "after", turns, "flicks of mine", flush=True)
tap(find("한 판 더")); check(lambda: (lambda t: t and t["mine"] == t["theirs"] == 5 and t["is"] == "내 차례")(table()), "another game begins with five stones a side")

# The sound.
tap(find("소리 끄기")); check(lambda: find("소리 켜기") and sound() == "false", "the sound can be turned off, and that is kept")
tap(find("소리 켜기")); check(lambda: find("소리 끄기") and sound() == "true", "and on again")

# Other shapes of screen: on its side, a short window, a narrow one, and large letters. The board and every button stay on the screen, and a stone can still be flicked.
def fits(what, width, height):
    xml = start(); t = table(xml); x0, y0, x1, y1 = t["box"]
    check(0 <= x0 < x1 <= width and 0 <= y0 < y1 <= height, f"{what}: the table is on the screen: {t['box']}")
    for x, y, across in t["my"] + t["their"]: check(x0 <= x - across / 2 and x + across / 2 <= x1 and y0 <= y - across / 2 and y + across / 2 <= y1 and across >= 30, f"{what}: a stone is on the table and large enough to take hold of: {(x, y, across)}")
    spots = [box(w, xml) for w in ("놀이 방법", "새 판", "소리 끄기")]
    for w, b in zip(("놀이 방법", "새 판", "소리 끄기"), spots): check(b and 0 <= b[0] < b[2] <= width and 0 <= b[1] < b[3] <= height and b[2] - b[0] >= 80 and b[3] - b[1] >= 80, f"{what}: {w} is on the screen and large enough to touch: {b}")
    check(spots[0][2] <= spots[1][0] + 2 and spots[1][2] <= spots[2][0] + 2, f"{what}: the three buttons stand side by side, none on another: {spots}")
    if t["is"] == "내 차례":
        before = (kept() or {}).get("raw"); games = record(); flick(t["my"][0], t["their"][0], .5)
        check(lambda: (kept() or {}).get("raw") != before or record() != games, f"{what}: a stone can still be flicked", 6); mine()
    shot(what.replace(" ", "-"))
sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(2); fits("on its side", 2400, 1080)
sh("settings put system user_rotation 0"); time.sleep(2)
sh("wm size 1080x1300"); time.sleep(2); fits("short window", 1080, 1300)
sh("wm size 720x1600"); time.sleep(2); fits("narrow window", 720, 1600)
sh("wm size reset; settings put system font_scale 1.3"); time.sleep(2); fits("large letters", 1080, 2400)
sh("settings put system font_scale 1.0")

# The release build: the shrunk app starts, a stone can be flicked, and the computer answers.
adb("uninstall", PKG); adb("install", "-r", RELEASE); PKG = "com.jeiel85.alkkagi"
xml = start(); t = table(xml); check(t["mine"] == t["theirs"] == 5 and t["is"] == "내 차례", f"the release build starts a new game: {t}")
flick(t["my"][2], t["their"][2], .6); time.sleep(1.5); t = mine(); shot("9-release"); check(t and (t["is"] == "내 차례" or t["is"] in ENDS), f"the release build plays a turn each: {t}")
log = adb("logcat", "-d", "-t", "3000"); bad = [l for l in log.splitlines() if "FATAL EXCEPTION" in l or ("AndroidRuntime" in l and "alkkagi" in l)]
check(not bad, f"nothing crashed: {bad[:3]}")
print("all good", flush=True)
