#!/usr/bin/env python3
# (v15.79) سويت اختبار المحاكي: قيادة البرنامج كيوزر حقيقي عبر adb + uiautomator dump.
# Suite A: فتح كل الصفحات + سكرين شوت · Suite C (لو فيه مفاتيح): فيديو يوتيوب طويل + بدء الترجمة.
# النتيجة: سكرين شوتس + checklog في emu-out/ + ملخص summary.txt — والتشيك لوج بيتسحب من البرنامج نفسه.
import json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

OUT = "emu-out"
PKG = "com.tttt.joyboy"
os.makedirs(OUT, exist_ok=True)
LOG = []

def run(c, timeout=60):
    try:
        return subprocess.run(c, shell=True, capture_output=True, text=True, timeout=timeout).stdout
    except Exception:
        return ""

def adb(c, timeout=60):
    return run("adb " + c, timeout)

def log(s):
    print(s)
    LOG.append(s)

def shot(name):
    adb(f"shell screencap -p /sdcard/{name}.png")
    adb(f"pull /sdcard/{name}.png {OUT}/{name}.png")
    log("shot: " + name)

def dump():
    adb("shell uiautomator dump /sdcard/ui.xml")
    r = run("adb pull /sdcard/ui.xml /tmp/ui.xml")
    if "1 file" not in r and "pulled" not in r:
        return None
    try:
        return ET.parse("/tmp/ui.xml").getroot()
    except Exception:
        return None

def find_node(root, t):
    if root is None:
        return None
    for n in root.iter("node"):
        txt = ((n.get("text") or "") + " " + (n.get("content-desc") or "")).strip()
        if t in txt and n.get("bounds"):
            return n
    return None

def tap_node(n):
    m = re.findall(r"\d+", n.get("bounds"))
    if len(m) != 4:
        return False
    x = (int(m[0]) + int(m[2])) // 2
    y = (int(m[1]) + int(m[3])) // 2
    adb(f"shell input tap {x} {y}")
    return True

def click_text(t, timeout=15):
    end = time.time() + timeout
    while time.time() < end:
        n = find_node(dump(), t)
        if n is not None and tap_node(n):
            log("click: " + t)
            return True
        dismiss_popups()
        time.sleep(2)
    log("MISS: " + t)
    return False

POPUPS = ("Allow", "ALLOW", "While using the app", "بعدين", "تخطي", "تخطّي", "حسنًا", "موافق", "سماح", "لاحقًا", "إغلاق", "Not now", "NOT NOW")

def dismiss_popups():
    for t in POPUPS:
        n = find_node(dump(), t)
        if n is not None:
            tap_node(n)
            time.sleep(1)

def pull_checklog(tag):
    run(f"mkdir -p {OUT}/checklog-{tag}")
    adb("root", timeout=20)
    time.sleep(2)
    run(f"adb pull /data/data/{PKG}/files/checklog/ {OUT}/checklog-{tag}/", timeout=60)
    log("checklog pulled: " + tag)

def main():
    req = {}
    try:
        req = json.load(open("dev-tests/test-request.json", encoding="utf-8"))
    except Exception:
        pass
    video = req.get("video", "https://youtu.be/aqz-KE-bpKQ")
    run_c = bool(os.environ.get("GEMINI_KEYS") or os.environ.get("GEMINI_KEY") or os.environ.get("GROQ_KEYS") or os.environ.get("GROQ_KEY")) and req.get("suite", "A") != "A"

    # ===== Suite A: smoke كل الصفحات =====
    adb(f"shell am force-stop {PKG}")
    adb(f"shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
    time.sleep(10)
    for _ in range(3):
        dismiss_popups()
        time.sleep(2)
    shot("01_home")
    for label, name in (("يوتيوب", "02_youtube"), ("المتصفح", "03_browser"), ("المزيد", "04_more")):
        dismiss_popups()
        click_text(label)
        time.sleep(5)
        dismiss_popups()
        shot(name)
    # المزيد ← الإعدادات ← عام ← قسم تشيك لوج
    click_text("الإعدادات")
    time.sleep(4)
    dismiss_popups()
    shot("05_settings")
    click_text("عام")
    time.sleep(3)
    dismiss_popups()
    shot("06_general")
    if click_text("تشيك لوج", timeout=8):
        time.sleep(2)
        shot("07_checklog")
    adb("shell input keyevent 4"); time.sleep(2)
    adb("shell input keyevent 4"); time.sleep(2)
    pull_checklog("A")

    # ===== Suite C: ترجمة حقيقية بالمفاتيح (فيديو قصير كامل + فيلم طويل بمراقبة) =====
    if run_c:
        short = req.get("video_short", "https://youtu.be/aqz-KE-bpKQ")
        monitor_min = int(req.get("monitor_minutes", 60))
        # 1) فيديو قصير: دورة كاملة من الأول للآخر (إثبات إن الترجمة بتكمل)
        adb(f"shell am force-stop {PKG}")
        adb(f'shell am start -a android.intent.action.VIEW -d "{short}" {PKG}')
        time.sleep(15)
        dismiss_popups()
        shot("10_short_player")
        click_text("ترجم", timeout=30)
        time.sleep(10)
        shot("11_short_translate")
        for i in range(6):
            time.sleep(30)
            dismiss_popups()
            shot(f"12_short_run_{i}")
        pull_checklog("Cshort")
        # 2) الفيلم الطويل: بدء الترجمة + مراقبة التقدم (تحميل موديل، أسطر مترجمة، تبديل مفاتيح، أخطاء)
        adb(f"shell am force-stop {PKG}")
        adb(f'shell am start -a android.intent.action.VIEW -d "{video}" {PKG}')
        time.sleep(20)
        dismiss_popups()
        shot("20_film_player")
        click_text("ترجم", timeout=30)
        time.sleep(10)
        shot("21_film_translate_start")
        samples = max(1, monitor_min // 5)
        for i in range(samples):
            time.sleep(300)
            dismiss_popups()
            shot(f"22_film_monitor_{i:02d}")
            adb("logcat -d -t 200 | grep -iE 'gemini|groq|engine|translate|whisper|moonshine|sensevoice' >> " + OUT + "/film-engine.log 2>/dev/null || true")
        # سحب ملفات تقدم الترجمة (subs بأصلها وترجمتها) للمقارنة بالمرجع
        run(f"mkdir -p {OUT}/progress")
        adb("root", timeout=20)
        time.sleep(2)
        dirs = adb(f"shell ls -d /data/data/{PKG}/files/progress* 2>/dev/null").split()
        for d in dirs:
            run(f"adb pull {d} {OUT}/progress/", timeout=120)
        pull_checklog("Cfilm")
    else:
        log("Suite C skipped: no engine keys or suite=A")

    # فحص كراشات
    crashes = run("adb logcat -d | grep -c FATAL")
    log("FATAL count in logcat: " + crashes.strip())
    open(f"{OUT}/summary.txt", "w", encoding="utf-8").write("\n".join(LOG) + "\n")
    print("EMUTEST DONE")

main()
