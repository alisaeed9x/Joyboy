#!/usr/bin/env python3
# زحف على البرنامج زرار زرار: كراش · زرار مابيعملش حاجة · خروج من البرنامج · تسريب شاشات.
import hashlib, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
MODE = os.environ.get("MODE", "phone")
OUT = "out"; PKG = "com.tttt.joyboy"; MAIN = PKG + "/com.tttt.subtitler.MainActivity"
os.makedirs(OUT, exist_ok=True)
T0 = time.time(); BUDGET = int(os.environ.get("BUDGET", "2400")); last_push = [0.0]

def sh(c, t=40):
    try: return subprocess.run(c, shell=True, capture_output=True, text=True, timeout=t, errors="replace").stdout
    except Exception: return ""
def adb(c, t=40): return sh("adb " + c, t)
def log(kind, msg):
    line = f"[{int(time.time()-T0)}s] {kind} | {msg}"
    print(line, flush=True)
    with open(f"{OUT}/report.txt", "a", encoding="utf-8") as f: f.write(line + "\n")
    if time.time() - last_push[0] > 90: push()
def push():
    last_push[0] = time.time(); sh("bash dev-tests/logic/push.sh", 120)

def crash_check(ctx):
    c = adb("logcat -d -b crash", 30)
    a = adb("shell \"logcat -d -s ActivityManager:E | grep -m3 'ANR in'\"", 30)
    if PKG in c or "FATAL EXCEPTION" in c:
        body = [l.split(": ", 1)[-1] for l in c.splitlines() if l.strip()]
        log("CRASH", ctx + "\n    " + "\n    ".join(body[:30]))
    if PKG in a: log("ANR", ctx + " :: " + a.strip()[:400])
    adb("logcat -c"); adb("logcat -b crash -c")

def dump():
    for _ in range(3):
        x = sh("adb exec-out uiautomator dump --compressed /dev/tty 2>/dev/null", 40)
        if "<hierarchy" in x:
            try: return ET.fromstring(x[x.index("<hierarchy"):x.rindex("</hierarchy>") + 12].encode())
            except Exception: pass
        sh("adb shell pkill -f uiautomator", 10); time.sleep(1)
    return None
def bnds(n):
    m = [int(v) for v in re.findall(r"\d+", n.get("bounds") or "")]
    return m if len(m) == 4 else None
def label(n):
    t = (n.get("text") or n.get("content-desc") or "").strip()
    if not t:
        t = " ".join((c.get("text") or c.get("content-desc") or "").strip() for c in n.iter("node")).strip()
    return (t or (n.get("resource-id") or "").split("/")[-1] or n.get("class", "?").split(".")[-1]).replace("\n", " ")[:50]
def clickables(r):
    res, seen = [], set()
    if r is None: return res
    for n in r.iter("node"):
        b = bnds(n)
        if n.get("clickable") != "true" or n.get("enabled") == "false" or not b: continue
        if b[2] - b[0] < 8 or b[3] - b[1] < 8 or tuple(b) in seen: continue
        seen.add(tuple(b)); res.append((label(n), b))
    return res
def sig(r):
    if r is None: return ""
    s = "|".join(f'{n.get("text")}{n.get("content-desc")}{n.get("bounds")}{n.get("checked")}{n.get("selected")}{n.get("focused")}'
                 for n in r.iter("node") if n.get("package") != "com.android.systemui")
    return hashlib.md5(re.sub(r"\d\d?:\d\d", "", s).encode()).hexdigest()
def pix():
    return sh("adb shell 'screencap | md5sum'", 30).split(" ")[0]
def fg():
    m = re.search(r"([A-Za-z0-9._]+)/[A-Za-z0-9.$_]+", adb("shell dumpsys activity activities | grep -m1 topResumedActivity"))
    return m.group(1) if m else "?"
def shot(name):
    adb(f"exec-out screencap -p > {OUT}/{name}.png"); sh(f"python3 -c \"from PIL import Image;i=Image.open('{OUT}/{name}.png').convert('RGB');i.thumbnail((500,900));i.save('{OUT}/{name}.jpg',quality=55)\" && rm {OUT}/{name}.png")
def tap(b): adb(f"shell input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}")
def key(k, n=1):
    for _ in range(n): adb(f"shell input keyevent {k}"); time.sleep(0.4)

def start():
    adb(f"shell am force-stop {PKG}")
    if MODE == "tv": adb(f"shell am start -n {PKG}/com.tttt.subtitler.TvActivity")
    else: adb(f"shell am start -n {MAIN}")
    time.sleep(6)
def goto(path):
    start()
    for lab in path:
        r = dump(); hit = next((b for l, b in clickables(r) if l == lab), None)
        if not hit: return False
        tap(hit); time.sleep(2.5)
    return True

SKIP = re.compile(r"مسح|امسح|حذف|احذف|إعادة ضبط|خروج|تسجيل الدخول|Sign in|Delete|Reset|إلغاء التثبيت|تحديث البرنامج|نزّل التحديث|تثبيت")
def crawl():
    visited, queue, tried = set(), [[]], set()
    while queue and time.time() - T0 < BUDGET:
        path = queue.pop(0); where = " > ".join(path) or "الرئيسية"
        if not goto(path): log("LOST", where); continue
        r = dump(); s = sig(r)
        crash_check(where)
        if s in visited: continue
        visited.add(s); shot(f"s{len(visited):02d}"); items = clickables(r)
        log("SCREEN", f"s{len(visited):02d} {where} :: " + " · ".join(l for l, _ in items))
        for l, b in items:
            if time.time() - T0 > BUDGET: break
            gk = (l, tuple(b))
            if gk in tried or SKIP.search(l): continue
            tried.add(gk)
            cur = dump()
            if sig(cur) != s:
                if not goto(path): break
                cur = dump()
            p0 = pix(); tap(b); time.sleep(2)
            ctx = f"{where} > «{l}» {b}"
            crash_check(ctx)
            f = fg()
            if f != PKG: log("LEFT", ctx + " -> " + f); goto(path); continue
            n = dump()
            if n is None: log("NODUMP", ctx)
            elif sig(n) == sig(cur):
                if pix() == p0: log("DEAD", ctx)
            else:
                new = [x for x, _ in clickables(n)]
                if len(path) < 2 and new: queue.append(path + [l])
    log("DONE", f"screens={len(visited)} taps={len(tried)} left={len(queue)}")
    log("MEM", " ".join(adb("shell dumpsys meminfo " + PKG + " | grep -E 'Activities|Views:|TOTAL PSS'").split()))

def session():
    return " ".join(re.findall(r"state=PlaybackState \{state=\S+, position=\d+|description=[^\n]{0,60}", adb("shell dumpsys media_session"))[:4])
def play(name):
    q = adb("shell content query --uri content://media/external/video/media --projection _id:_display_name")
    m = re.search(r"_id=(\d+), _display_name=" + re.escape(name), q)
    if not m: log("SETUP", "مفيش ميديا " + name); return False
    adb(f"shell am start -a android.intent.action.VIEW -d content://media/external/video/media/{m.group(1)} -t video/mp4 -n {MAIN} --grant-read-uri-permission")
    time.sleep(7); return True
def step(name, act, wait=3):
    act(); time.sleep(wait); crash_check("player: " + name)
    log("STEP", f"{name} :: fg={fg()} :: {session()}"); shot("p_" + str(int(time.time() - T0)))
def player():
    start()
    if not play("jb_a.mp4"): return
    step("فتح فيديو", lambda: None)
    for n, k in [("pause", 85), ("play", 85), ("seek right", 22), ("next بعد تقديم على طول", 87), ("next مرتين بسرعة", 87), ("prev", 88)]:
        step(n, lambda k=k: key(k, 2 if "مرتين" in n else 1))
    step("home", lambda: key(3)); step("رجوع", lambda: adb(f"shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1"))
    step("لف الشاشة", lambda: (adb("shell settings put system accelerometer_rotation 0"), adb("shell settings put system user_rotation 1")), 5)
    step("لف رجوع", lambda: adb("shell settings put system user_rotation 0"), 5)
    step("قفل وفتح", lambda: (key(26), time.sleep(3), key(224), key(82)), 4)
    step("إظهار الأزرار", lambda: adb("shell input tap 500 500"), 1)
    for l, b in clickables(dump()):
        if SKIP.search(l): continue
        if fg() != PKG or "PlayerActivity" not in adb("shell dumpsys activity activities | grep -m1 topResumedActivity"):
            play("jb_a.mp4")
        adb("shell input tap 500 500"); time.sleep(0.8)
        r0 = dump()
        if not any(x == l for x, _ in clickables(r0)): adb("shell input tap 500 500"); time.sleep(0.8)
        step("زرار «" + l + "»", lambda b=b: tap(b), 2)
        sheet = [x for x, _ in clickables(dump())]
        log("SHEET", f"«{l}» -> " + " · ".join(sheet[:40]))
        key(4)

def dpad():
    start(); seen = set(); stuck = 0
    for i, k in enumerate(([20]*8 + [22]*6 + [21]*6 + [20]*8 + [19]*16 + [22, 23, 20, 20, 22, 23, 4, 4]) * 3):
        if time.time() - T0 > BUDGET: break
        key(k); time.sleep(0.8)
        r = dump()
        foc = next((label(n) + str(bnds(n)) for n in r.iter("node") if n.get("focused") == "true"), None) if r is not None else None
        crash_check(f"dpad #{i} key={k} focus={foc}")
        if fg() != PKG: log("LEFT", f"dpad #{i} key={k} -> {fg()}"); start(); continue
        stuck = stuck + 1 if foc is None else 0
        if stuck == 4: log("NOFOCUS", f"dpad #{i} مفيش حاجة متعلّمة بالريموت"); shot(f"nf{i}")
        if foc and foc not in seen: seen.add(foc); log("FOCUS", foc)
    shot("tv_end")

def monkey():
    for seed in (7, 1234, 9001, 4242):
        if time.time() - T0 > BUDGET: break
        start()
        o = sh(f"adb shell monkey -p {PKG} -s {seed} --throttle 150 --pct-syskeys 0 --pct-appswitch 8 --ignore-security-exceptions -v 2500", 600)
        i = o.find("// CRASH"); j = o.find("// NOT RESPONDING")
        if i >= 0: log("CRASH", f"monkey seed={seed}\n" + o[i:i+2500])
        elif j >= 0: log("ANR", f"monkey seed={seed}\n" + o[j:j+1500])
        else: log("OK", f"monkey seed={seed}")
        crash_check(f"monkey {seed}"); shot(f"m{seed}")

adb("logcat -c")
try:
    {"phone": lambda: (player(), crawl()), "tv": lambda: (dpad(), crawl()), "monkey": monkey}[MODE]()
finally:
    crash_check("النهاية"); push()
