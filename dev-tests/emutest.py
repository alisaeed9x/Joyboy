#!/usr/bin/env python3
# (v15.79) سويت اختبار المحاكي: قيادة البرنامج كيوزر حقيقي عبر adb + uiautomator dump.
# Suite A: فتح كل الصفحات + سكرين شوت · Suite C (لو فيه مفاتيح): فيديو يوتيوب طويل + بدء الترجمة.
# النتيجة: سكرين شوتس + checklog في emu-out/ + ملخص summary.txt — والتشيك لوج بيتسحب من البرنامج نفسه.
import json, os, re, subprocess, sys, time
from collections import Counter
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

def foreground_pkg():
    # mResumedActivity هو التطبيق المرئي فعلًا — من غير fallback: نافذة overlay بتاعة التطبيق كانت بتدّي نتيجة إيجابية كاذبة
    # topResumedActivity بس (سطر واحد فريد) — mResumedActivity بتتكرر لكل task فبتدّي نتيجة غلط
    out = adb("shell dumpsys activity activities | grep -i 'topResumedActivity'", timeout=30)
    m = re.search(r"([A-Za-z0-9._]+)/[A-Za-z0-9.$_]+", out)
    if m:
        return m.group(1)
    out = adb("shell dumpsys window | grep mCurrentFocus", timeout=20)
    m = re.search(r"([A-Za-z0-9._]+)/[A-Za-z0-9.$_]+", out)
    return m.group(1) if m else "?"

def wait_foreground(timeout=45):
    # انتظار محدود لرجوع التطبيق للمقدمة — فتح الإعدادات من شاشة الريموت بياخد ~20ث على
    # المحاكي البطيء (مهمة جديدة، واللانشر بيظهر في النص). الفحص اللحظي كان بيعمل فشل كاذب.
    end = time.time() + timeout
    while time.time() < end:
        if foreground_pkg() == PKG:
            return True
        time.sleep(3)
    return False

def ensure_app(tries=3):
    # التأكد إن التطبيق في المقدمة فعلًا قبل أي ضغطة؛ إعادة تشغيل بالـmonkey لو طلعنا بره
    for i in range(tries):
        for _ in range(20):
            if foreground_pkg() == PKG:
                return True
            time.sleep(3)
        # فتح MainActivity صراحة: monkey بيختار أيقونة لانشر عشوائية (فيه أيقونة «ريموت التلفزيون»
        # منفصلة — مسارها فيه بَج: أي زرار تنقل بيقفل التطبيق). MainActivity مضمونة.
        if i == 0:
            adb(f"shell am start -n {PKG}/com.tttt.subtitler.MainActivity")
        else:
            adb(f"shell am force-stop {PKG}")
            adb(f"shell am start -n {PKG}/com.tttt.subtitler.MainActivity")
        time.sleep(8)
    log("ensure_app FAILED, resumed=" + foreground_pkg() + " raw=" + adb("shell dumpsys activity activities | grep -iE 'mResumedActivity|topResumedActivity'", timeout=30)[:200])
    return False

def shot(name):
    adb(f"shell screencap -p /sdcard/{name}.png")
    adb(f"pull /sdcard/{name}.png {OUT}/{name}.png")
    x = run("adb exec-out uiautomator dump --compressed /dev/tty 2>/dev/null", timeout=60)
    if "<hierarchy" in x:
        open(f"{OUT}/{name}.xml", "w", encoding="utf-8").write(x[x.index("<hierarchy"):])
    log("shot: " + name)

def dump():
    # الشاشات التقيلة/المتحركة بتكسر uiautomator dump (null root) — exec-out مباشرة + --compressed + قتل بقايا العمليات
    for _ in range(6):
        run("adb shell pkill -f uiautomator 2>/dev/null", timeout=15)
        time.sleep(1)
        x = run("adb exec-out uiautomator dump --compressed /dev/tty 2>/dev/null", timeout=60)
        if "<hierarchy" in x:
            x = x[x.index("<hierarchy"):]
            try:
                return ET.fromstring(x.encode("utf-8"))
            except Exception:
                pass
        r = run("adb shell uiautomator dump --compressed /sdcard/ui.xml 2>&1", timeout=45)
        if "null root" not in r:
            x = adb("shell cat /sdcard/ui.xml", timeout=30)
            if "<hierarchy" in x:
                try:
                    return ET.fromstring(x.encode("utf-8"))
                except Exception:
                    pass
        time.sleep(2)
    log("dump failed (null root / read error)")
    return None

def find_node(root, t):
    if root is None:
        return None
    exact = None
    for n in root.iter("node"):
        txt = ((n.get("text") or "") + " " + (n.get("content-desc") or "")).strip()
        if not n.get("bounds"):
            continue
        if txt == t or (n.get("text") or "") == t or (n.get("content-desc") or "") == t:
            return n
        if exact is None and t in txt:
            exact = n
    return exact

def tap_node(n):
    m = re.findall(r"\d+", n.get("bounds"))
    if len(m) != 4:
        return False
    x = (int(m[0]) + int(m[2])) // 2
    y = (int(m[1]) + int(m[3])) // 2
    adb(f"shell input tap {x} {y}")
    return True

def tap_frac(fx, fy):
    size = adb("shell wm size", timeout=15)
    m = re.findall(r"(\d+)x(\d+)", size)
    w, h = (int(m[-1][0]), int(m[-1][1])) if m else (720, 1600)
    adb(f"shell input tap {int(w*fx)} {int(h*fy)}")
    log(f"tap-frac: {fx},{fy}")

NAV_TABS = {"يوتيوب": 0.73, "YouTube": 0.73, "المتصفح": 0.567, "Browser": 0.567, "المزيد": 0.12, "More": 0.12, "ميديا": 0.89, "Media": 0.89, "سجل": 0.327}

def click_nav(cands):
    # إحداثيات أولًا: شريط التنقل ثابت مكانه، والضغط بالنص ممكن يصيب زرار جوه الشاشة بيفتح تطبيق بره (يوتيوب)
    ensure_app()
    tap_frac(NAV_TABS.get(cands[0], 0.5), 0.92)
    time.sleep(4)
    fg = foreground_pkg()
    if fg != PKG:
        log("nav left app -> " + fg)
        adb("shell input keyevent 4")
        time.sleep(2)
        ensure_app()
    return True

def click_text(t, timeout=15):
    return click_any([t], timeout)

def click_any(cands, timeout=15):
    end = time.time() + timeout
    while time.time() < end:
        root = dump()
        for t in cands:
            n = find_node(root, t)
            if n is not None and tap_node(n):
                log("click: " + t)
                return True
        dismiss_popups()
        time.sleep(2)
    log("MISS: " + "/".join(cands))
    return False

POPUPS = ("OK", "Wait", "العربية", "Allow", "ALLOW", "While using the app", "Got it", "Continue", "Next", "بعدين", "تخطي", "تخطّي", "حسنًا", "موافق", "سماح", "لاحقًا", "متابعة", "إغلاق", "Not now", "NOT NOW")

def short_match(n, t):
    # نص قصير بس: عنوان الدايالوج الطويل (فيه "Allow ...") مستبعد، وصف الزرار نفسه هو اللي يتضغط
    for f in (n.get("text") or "", n.get("content-desc") or ""):
        f = f.strip()
        if f and t in f and len(f) <= len(t) + 8:
            return True
    return False

def dismiss_popups():
    # ضغطة واحدة لكل dump جديد — إحداثيات الـdump بتبقى stale بعد أول ضغطة
    for _ in range(10):
        root = dump()
        if root is None:
            return
        tapped = False
        alltext = []
        for n in root.iter("node"):
            for f in (n.get("text") or "", n.get("content-desc") or ""):
                if f.strip():
                    alltext.append(f.strip())
            if not tapped and n.get("bounds"):
                for t in POPUPS:
                    if short_match(n, t):
                        tap_node(n)
                        log("popup: " + t)
                        tapped = True
                        break
        if tapped:
            time.sleep(2)
            continue
        joined = " ".join(alltext)
        if "Language" in joined or "اللغة" in joined:
            # شيت اللغة مودال — لو مفيش صف قابل للضغط ظاهر نقفله بـBACK
            adb("shell input keyevent 4")
            time.sleep(2)
            continue
        return

def pull_checklog(tag):
    run(f"mkdir -p {OUT}/checklog-{tag}")
    adb("root", timeout=20)
    time.sleep(2)
    run(f"adb pull /data/data/{PKG}/files/checklog/ {OUT}/checklog-{tag}/", timeout=60)
    log("checklog pulled: " + tag)

# ===== Suite D: تدقيق واجهة =====

def bounds_of(n):
    m = re.findall(r"\d+", n.get("bounds") or "")
    return tuple(int(x) for x in m) if len(m) == 4 else None

def center(b):
    return ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)

def clickable_nodes(root):
    out = []
    if root is None:
        return out
    for n in root.iter("node"):
        if n.get("clickable") != "true":
            continue
        b = bounds_of(n)
        if not b or b[2] - b[0] < 8 or b[3] - b[1] < 8:
            continue
        label = ((n.get("text") or "").strip() or (n.get("content-desc") or "").strip() or (n.get("resource-id") or "").split("/")[-1])
        out.append((label[:40] or "?", b))
    # dedupe بالتسمية+المكان
    seen, res = set(), []
    for l, b in out:
        k = (l, b)
        if k not in seen:
            seen.add(k); res.append((l, b))
    return res

def overlap_flag(root, b):
    """عنصر آخر فوق مركز الزرار وجاي بعده في الـz-order (متاخر في الـdump) = غالبًا متغطي"""
    if root is None:
        return ""
    cx, cy = center(b)
    nodes = list(root.iter("node"))
    idx = -1
    for i, n in enumerate(nodes):
        if bounds_of(n) == b:
            idx = i
    cover = []
    for n in nodes[idx + 1:] if idx >= 0 else []:
        nb = bounds_of(n)
        if nb and nb[0] <= cx <= nb[2] and nb[1] <= cy <= nb[3]:
            cl = ((n.get("text") or "").strip() or (n.get("content-desc") or "").strip() or n.get("class") or "")
            if cl and "joyboy" in (n.get("package") or ""):
                cover.append(cl.split(".")[-1][:30])
    return "متغطي بـ: " + "، ".join(cover[:2]) if cover else ""

def dump_signature(root):
    if root is None:
        return ""
    texts = sorted(((n.get("text") or "") for n in root.iter("node") if (n.get("text") or "").strip()))
    focus = adb("shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -2")
    return "|".join(texts) + "#" + focus

def ime_shown():
    out = adb("shell dumpsys input_method | grep -c mInputShown=true || true")
    try:
        return int((out or "0").strip().splitlines()[0]) > 0
    except Exception:
        return False


def audit_screen(sname, report):
    root = dump()
    nodes = clickable_nodes(root)
    report.append(f"\n## شاشة {sname} — {len(nodes)} زرار/عنصر قابل للدوس")
    shot(f"audit-{sname}-0-full")
    for i, (label, b) in enumerate(nodes[:30]):
        sig0 = dump_signature(dump())
        cover = overlap_flag(dump(), b)
        x, y = center(b)
        is_field = ("ابحث" in label) or ("Search" in label)
        adb(f"shell input tap {x} {y}")
        time.sleep(3)
        if is_field:
            adb("shell input text joyboy")
            time.sleep(2)
        sig1 = dump_signature(dump())
        eff = sig1 != sig0 or (is_field and ime_shown())
        if not eff:
            # فرصة تانية للشاشات البطيئة (الإعدادات بتفتح في مهمة منفصلة ~20 ثانية) قبل حكم «مفيش تأثير»
            time.sleep(15)
            sig1 = dump_signature(dump())
            eff = sig1 != sig0
        effect = "تأثير ✅" if eff else "مفيش تأثير ❌"
        line = f"- [{i+1}] «{label}»: {effect}" + (f" — {cover}" if cover else "")
        report.append(line)
        log("audit " + sname + ": " + line)
        if eff:
            shot(f"audit-{sname}-{i+1:02d}-after")
            adb("shell input keyevent 4")
            time.sleep(2)
            if is_field:
                adb("shell input keyevent 4")   # رجوع إضافي: الأولى بتقفل الكيبورد
                time.sleep(2)
            dismiss_popups()


def suite_audit():
    report = ["# تقرير تدقيق الواجهة (UI audit)\n", "كل زرار اتداس فعلي على المحاكي واتسجل تأثيره.\n"]
    adb(f"shell am force-stop {PKG}")
    adb(f"shell am start -n {PKG}/com.tttt.subtitler.MainActivity")   # مش monkey: أيقونة الريموت العشوائية فيها بَج قفل
    ensure_app()
    time.sleep(10)
    for _ in range(3):
        dismiss_popups(); time.sleep(2)
    for sname, nav in (("home", None), ("youtube", ["يوتيوب", "YouTube"]), ("browser", ["المتصفح", "Browser"]), ("more", ["المزيد", "More"]), ("settings", ["الإعدادات", "Settings"])):
        ensure_app()
        if nav:
            if not click_any(nav, timeout=10):
                report.append(f"\n## شاشة {sname} — مش قادر أوصلها (زرار {'/'.join(nav)} MISS)")
                continue
            time.sleep(8)
            if sname == "youtube":
                # تبويب يوتيوب بيستهدف فتح يوتيوب خارجيًا (سلوك موثّق في التطبيق وchecklog) — مش شرط فورجراوند
                pkg = foreground_pkg()
                if pkg != PKG:
                    report.append(f"\n## شاشة youtube — فتح خارجي متوقع ✅ (foreground: {pkg})")
                    log("audit youtube: external open as documented (" + pkg + ")")
                    adb("shell input keyevent 4"); time.sleep(2)
                    adb(f"shell am start -n {PKG}/com.tttt.subtitler.MainActivity")
                    ensure_app(); time.sleep(3)
                    continue
            if not wait_foreground(30):
                fail(f"audit {sname}: app left foreground after nav")
            if sname == "settings":
                time.sleep(18)   # الإعدادات بتفتح في مهمة منفصلة ببطء
            time.sleep(4)
            dismiss_popups()
        if foreground_pkg() != PKG:
            fail(f"audit {sname}: not foreground before audit")
        audit_screen(sname, report)
        # رجوع للهوم قبل الشاشة اللي بعدها
        adb("shell input keyevent 4"); time.sleep(1); adb("shell input keyevent 4"); time.sleep(2)
        dismiss_popups()
    open(f"{OUT}/audit-report.md", "w", encoding="utf-8").write("\n".join(report) + "\n")
    log("audit report written")


def png_sample(path, fx, fy):
    # فك PNG خام بدون مكتبات: نرجّع (r,g,b) عند إحداثيات نسبية — إثبات بصري حتمي مستقل عن uiautomator
    import zlib, struct
    d = open(path, "rb").read()
    assert d[:8] == b"\x89PNG\r\n\x1a\n"
    pos = 8; w = h = None; ctype = 6; idat = b""
    while pos < len(d):
        ln = struct.unpack(">I", d[pos:pos+4])[0]
        typ = d[pos+4:pos+8]
        if typ == b"IHDR":
            w = struct.unpack(">I", d[pos+8:pos+12])[0]
            h = struct.unpack(">I", d[pos+12:pos+16])[0]
            ctype = d[pos+17]
        elif typ == b"IDAT":
            idat += d[pos+8:pos+8+ln]
        elif typ == b"IEND":
            break
        pos += 12 + ln
    ch = {0:1, 2:3, 3:1, 4:2, 6:4}[ctype]
    raw = zlib.decompress(idat)
    stride = w * ch
    out = bytearray()
    prev = bytearray(stride)
    i = 0
    for _y in range(h):
        f = raw[i]; i += 1
        line = bytearray(raw[i:i+stride]); i += stride
        for x in range(stride):
            a = line[x-ch] if x >= ch else 0
            b = prev[x]
            c = prev[x-ch] if x >= ch else 0
            if f == 1: line[x] = (line[x] + a) & 255
            elif f == 2: line[x] = (line[x] + b) & 255
            elif f == 3: line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                pp = a + b - c
                pa, pb, pc = abs(pp-a), abs(pp-b), abs(pp-c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[x] = (line[x] + pr) & 255
        out += line
        prev = line
    px = min(w-1, int(w*fx)); py = min(h-1, int(h*fy))
    o = py*stride + px*ch
    return (out[o], out[o+1], out[o+2])

def pixel_assert(path, fx, fy, lo, hi, name):
    r, g, b = png_sample(path, fx, fy)
    ok = all(lo[i] <= v <= hi[i] for i, v in enumerate((r, g, b)))
    log(f"pixel {name}: ({r},{g},{b}) {'ok' if ok else 'MISMATCH'}")
    return ok


EXPECTED_HOME = ("أزرار الاتجاهات", "موافق", "المكتبة", "ترجم", "يوتيوب", "المتصفح", "السجل", "الاشتراكات", "تسجيل الدخول", "إعادة المحاولة", "سجل المشاهدات", "ميديا", "المزيد")

def fail(msg):
    log("ASSERT FAIL: " + msg)
    try:
        shot("fail_state")
    except Exception:
        pass
    raise SystemExit(1)

def kill_launcher():
    # اللانشر بيعمل ANR متكرر على المحاكي البطيء والدايالوج بيسيطر على شجرة accessibility — نوقفه خالص (مش بنروح home أثناء الاختبار)
    adb("shell am force-stop com.google.android.apps.nexuslauncher")
    adb("shell am force-stop com.android.launcher3")
    log("launcher force-stopped")

def suite_proof():
    """إثبات حتمي لشاشة واحدة: التطبيق في المقدمة + بكسلات الشاشة الرئيسية صحيحة. أي فشل = رن أحمر."""
    adb(f"shell am force-stop {PKG}")
    adb(f"shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
    if not ensure_app():
        fail("launch: app never reached foreground")
    kill_launcher()
    for _ in range(3):
        dismiss_popups()
        if foreground_pkg() != PKG:
            ensure_app() or fail("popups: lost foreground")
        time.sleep(2)
    if foreground_pkg() != PKG:
        fail("foreground before stability wait")
    time.sleep(6)
    if foreground_pkg() != PKG:
        fail("stability: app left foreground after 6s")
    shot("01_home")
    # المحاولة الأولى: إثبات نصي من شجرة accessibility (اللانشر مقتول فمفيش دايالوج ANR يسيطر عليها)
    proved = ""
    for _ in range(6):
        root = dump()
        if root is not None:
            parts = []
            for n in root.iter("node"):
                parts.append(n.get("text") or "")
                parts.append(n.get("content-desc") or "")
            txt = " ".join(parts)
            hits = [t for t in EXPECTED_HOME if t in txt]
            if hits:
                proved = "a11y:" + ",".join(hits[:4])
                break
        time.sleep(2)
    if not proved:
        # بديل بصري حتمي: بكسلات شاشة الريموت (D-pad) أو شاشة الاشتراكات — الاتنين شاشات هوم معروفة للتطبيق
        okA = pixel_assert(f"{OUT}/01_home.png", 0.577, 0.288, (150, 0, 0), (255, 100, 90), "dpad-red-youtube")
        okA = pixel_assert(f"{OUT}/01_home.png", 0.848, 0.288, (0, 0, 120), (120, 130, 255), "dpad-blue-library") and okA
        okB = pixel_assert(f"{OUT}/01_home.png", 0.35, 0.527, (170, 160, 140), (245, 235, 215), "subs-beige-login")
        okB = pixel_assert(f"{OUT}/01_home.png", 0.5, 0.3, (0, 0, 0), (60, 60, 70), "subs-dark-bg") and okB
        if okA:
            proved = "pixels:dpad-home"
        elif okB:
            proved = "pixels:subscriptions-home"
        else:
            fail("home screen not proven (a11y empty + pixels match neither known home)")
    log("PROOF PASS 1: foreground=" + PKG + " home=[" + proved + "]")
    shot("02_home_proven")
    # شاشة 2: صف «المزيد» المنزلق لازم يظهر «الإعدادات»
    tap_frac(0.12, 0.92)
    time.sleep(3)
    if foreground_pkg() != PKG:
        fail("more-row: app left foreground after tapping المزيد")
    shot("03_more")
    proved2 = False
    for _ in range(4):
        root = dump()
        if root is not None:
            txt = " ".join(((n.get("text") or "") + " " + (n.get("content-desc") or "")) for n in root.iter("node"))
            if "الإعدادات" in txt:
                proved2 = True
                break
        time.sleep(2)
    if not proved2:
        fail("more row did not expose الإعدادات in a11y tree")
    log("PROOF PASS 2: more-row shows الإعدادات")
    # شاشة 3: الإعدادات نفسها
    if not click_any(["الإعدادات"], timeout=10):
        fail("settings entry not tappable in more row")
    if not wait_foreground(60):
        fail("settings: app left foreground")
    shot("04_settings")
    proved3 = False
    for _ in range(12):
        root = dump()
        if root is not None:
            txt = " ".join(((n.get("text") or "") + " " + (n.get("content-desc") or "")) for n in root.iter("node"))
            if "الإعدادات" in txt or "عام" in txt:
                proved3 = True
                break
        time.sleep(3)
    if not proved3:
        fail("settings screen not proven")
    shot("04_settings_proven")   # سكرينشوت بعد ثبوت الشجرة — 04_settings الأصلية بتتاخد في نص التحويلة
    log("PROOF PASS 3: settings screen verified")
    # شاشات 4-6: التبويبات الداخلية — الضغط على زرار التاب نفسه من شجرة a11y (الإحداثيات الثابتة
    # بتصيب عدّاد النت NET بين السجل والمتصفح فيفتح ورقة «استهلاك الداتا»). كل تاب له علامة
    # محتوى خاصة بشاشته — محتوى عربي عام مش كفاية (الورقة الغلط كانت بتعدّي الفحص القديم).
    adb("shell input keyevent 4")
    time.sleep(2)

    def tab_tap(labels, frac):
        root = dump()
        size = adb("shell wm size", timeout=15)
        sm = re.findall(r"(\d+)x(\d+)", size)
        hh = int(sm[-1][1]) if sm else 2400
        if root is not None:
            for n in root.iter("node"):
                raw = ((n.get("text") or "") + " " + (n.get("content-desc") or "")).replace("\n", " ").strip()
                if not n.get("bounds"):
                    continue
                bm = re.findall(r"\d+", n.get("bounds"))
                # بس أزرار الشريط السفلي (آخر 15% من الشاشة) — رف «المتصفح» جوه شاشة السجل كان بيبتلع الضغطة
                if len(bm) != 4 or (int(bm[1]) + int(bm[3])) // 2 < int(hh * 0.85):
                    continue
                for lb in labels:
                    if lb in raw and len(raw) <= len(lb) + 10:
                        if tap_node(n):
                            log("tab-tap: " + lb)
                            return
        tap_frac(frac, 0.92)

    for name, labels, markers, frac in (
        ("media",   ("ميديا", "الفيديوهات"), ("ابحث باسم الفيديو", "مفيش فيديوهات"), 0.87),
        ("history", ("سجل المشاهدات",),      ("لسه مفيش حاجة اتشافت", "السجل بيبدأ"), 0.44),
        ("browser", ("المتصفح",),            ("أخبار جوجل", "بحث جديد", "WEBVIEW"), 0.575),
    ):
        ensure_app()
        okTab = False
        for attempt in range(2):
            tab_tap(labels, frac)
            if not wait_foreground(30):
                fail(f"tab {name}: app left foreground")
            time.sleep(2)
            shot(f"05_tab_{name}")
            sheet = False
            for _ in range(4):
                root = dump()
                if root is not None:
                    txt = " ".join(((n.get("text") or "") + " " + (n.get("content-desc") or "")) for n in root.iter("node"))
                    if "استهلاك الداتا" in txt:
                        sheet = True
                        break
                    classes = " ".join(n.get("class") or "" for n in root.iter("node"))
                    if any(mk in txt for mk in markers) or ("WEBVIEW" in markers and "WebView" in classes):
                        okTab = True
                        break
                time.sleep(2)
            if sheet:
                log(f"tab {name}: data-usage sheet (NET pill) — back + retry")
                adb("shell input keyevent 4")
                time.sleep(2)
                continue
            if okTab:
                break
            log(f"tab {name}: marker not seen — retry tap")
        if not okTab:
            fail(f"tab {name}: screen-specific marker missing (" + "/".join(markers) + ")")
        shot(f"05_tab_{name}_proven")   # سكرينشوت بعد ثبوت العلامة
        log("PROOF PASS tab: " + name)

def count_progress():
    adb("root", timeout=20); time.sleep(1)
    out = adb("shell sh -c 'cat /data/data/" + PKG + "/files/progress*/*.json 2>/dev/null | wc -l'")
    try:
        return int((out or "0").strip().splitlines()[-1])
    except Exception:
        return 0


def count_subs():
    """عدد الأسطر المترجمة الفعلي (مجموع subs في كل ملفات التقدم) — مانع النجاح الزائف: ملف فاضي برضه متعدد الأسطر فعدّاد الأسطر النصية مش كفاية"""
    adb("root", timeout=20); time.sleep(1)
    files = adb("shell ls /data/data/" + PKG + "/files/progress*/*.json 2>/dev/null").split()
    n = 0
    for f in files:
        try:
            d = json.loads(adb("shell cat " + f))
            n += len(d.get("subs") or [])
        except Exception:
            pass
    return n


def suite_e(req, report):
    video = req.get("video", "https://www.youtube.com/watch?v=DLKjmuAq3k8")
    switch_to = req.get("switch_to", "gemini")
    eng0 = req.get("engine", "groq")
    report.append("# Suite E: تبديل المحرك أثناء الترجمة (%s ← %s) + سلوك الأزرار أثناء التشغيل" % (eng0, switch_to))
    # 1) بدء ترجمة الفيلم بالمحرك الأول
    if not start_translation(video):
        fail("E: زرار الترجمة MISS على المشغل (محاولات الإعادة مستنفدة — حائط يوتيوب؟)")
    shot("E0_player")
    time.sleep(15)
    shot("E1_translate_started")
    if foreground_pkg() != PKG:
        fail("E: التطبيق مش في الفورجراوند بعد بدء الترجمة")
    # 2) ترجمة شغالة ~دقيقتين
    time.sleep(105)
    p1 = count_progress()
    report.append("- بعد بدء الترجمة بـ %s: أسطر التقدم = %d" % (eng0, p1))
    shot("E2_translating")
    # 3) أزرار أثناء الترجمة: لفة تبويبات ورجوع
    for cands, nm in ((["المتصفح"], "browser"), (["ميديا"], "media")):
        click_nav(cands); time.sleep(4); dismiss_popups()
        if foreground_pkg() != PKG:
            fail("E: التطبيق خرج من الفورجراوند وهو بيترجم بعد فتح " + nm)
        shot("E3_nav_" + nm)
        report.append("- فتح %s أثناء الترجمة: التطبيق ثابت ✅" % nm)
    adb(f'shell am start -a android.intent.action.VIEW -d "{video}" {PKG}')
    time.sleep(10); dismiss_popups()
    shot("E4_back_to_player")
    time.sleep(60)
    p2 = count_progress()
    report.append("- بعد اللفة + دقيقة رجوع: أسطر التقدم = %d (%s)" % (p2, "بيزيد ✅" if p2 > p1 else "واقف ❌"))
    if p2 <= p1:
        fail("E: الترجمة وقفت بعد التنقل بين التبويبات (p1=%d p2=%d)" % (p1, p2))
    # 4) تبديل المحرك من الإعدادات وهي شغالة
    if not click_any(["الإعدادات", "Settings"], timeout=10):
        fail("E: زرار الإعدادات MISS")
    time.sleep(20)   # الإعدادات مهمة منفصلة بطيئة
    dismiss_popups()
    shot("E5_settings")
    if not click_any(["الترجمة"], timeout=12):
        fail("E: قسم الترجمة MISS في الإعدادات")
    time.sleep(3)
    shot("E5b_general_section")
    if not click_any(["محرك الترجمة", "محرك"], timeout=12):
        fail("E: صف محرك الترجمة MISS")
    time.sleep(3)
    shot("E6_engine_picker")
    target = {"gemini": ["جيميناي", "Gemini"], "groq": ["جروك", "Groq"]}.get(switch_to, [switch_to])
    if not click_any(target, timeout=12):
        fail("E: اختيار %s MISS في قائمة المحركات" % switch_to)
    time.sleep(5)
    shot("E7_engine_switched")
    report.append("- اتختار %s من الإعدادات والترجمة شغالة" % switch_to)
    adb("shell input keyevent 4"); time.sleep(2); adb("shell input keyevent 4"); time.sleep(2)
    if foreground_pkg() != PKG:
        fail("E: التطبيق كرش/تعلّق بعد تبديل المحرك")
    # 5) رجوع للفيلم وتأكيد استئناف الترجمة
    adb(f'shell am start -a android.intent.action.VIEW -d "{video}" {PKG}')
    time.sleep(15); dismiss_popups()
    shot("E8_player_after_switch")
    pw = count_progress()
    time.sleep(45)
    p3 = count_progress()
    resumed = p3 > pw
    if not resumed:
        click_any(["ترجم", "Translate", "ترجمة"], timeout=15)
        time.sleep(45)
        p3 = count_progress()
        resumed = p3 > pw
        report.append("- الترجمة احتاجت إعادة تشغيل يدوية بعد التبديل " + ("واشتغلت ✅" if resumed else "ولسه واقفة ❌"))
    else:
        report.append("- الترجمة استأنفت لوحدها بعد التبديل ✅")
    report.append("- أسطر التقدم بعد التبديل: %d" % p3)
    if not resumed:
        fail("E: الترجمة مش راجعة بعد التبديل للمحرك الجديد (pw=%d p3=%d)" % (pw, p3))
    if foreground_pkg() != PKG:
        fail("E: التطبيق مش في الفورجراوند في نهاية السيناريو")
    shot("E9_final")


def engine_state():
    """حالة المحرك من لوج التطبيق الداخلي — لحظية، بدل انتظار أول جملة (فك الصوت على المحاكي بطيء ~2 د/باتش)"""
    t = run(f"adb shell tail -c 20000 /data/data/{PKG}/files/session_log.txt", timeout=30)
    if "اتمنع (key)" in t: return "blocked:key"
    if "اتمنع (model)" in t: return "blocked:model"
    # بدء فعلي: «🧭 بدء:» = beginTranslate عدّى كل البوابات (بيشتغل للمحركين) · «شغّال … باتش» = جيميناي · «باتشات متبعتة» = جروك
    if "🧭 بدء:" in t or "باتشات متبعتة" in t or ("شغّال" in t and "باتش" in t): return "started"
    if "طلب بدء الترجمة" in t: return "requested"
    return ""


def pull_session_log():
    """يسحب لوج التطبيق الداخلي (LogStore files/session_log.txt) للآرتيفاكت ويطبع سطور البدء/الأخطاء — تشخيص ليه الترجمة ما بدأتش"""
    try:
        run(f"adb pull /data/data/{PKG}/files/session_log.txt {OUT}/session_log.txt", timeout=30)
        txt = open(f"{OUT}/session_log.txt", encoding="utf-8", errors="replace").read()
        keys = ["بدء الترجمة", "autotr", "مؤجّل", "مفتاح", "موديل", "فشل", "⛔", "⚠", "بدأ المحرك", "فتح فيديو"]
        hits = [l for l in txt.splitlines() if any(k in l for k in keys)]
        for l in hits[-25:]:
            log("session_log: " + l[:180])
        log(f"session_log: {len(txt.splitlines())} سطر إجمالي")
    except Exception as e:
        log("session_log pull failed: " + str(e))


def start_translation(video, vtype=""):
    """يفتح الفيديو ويدوس ترجم؛ بيكشف حائط يوتيوب (Sign in to confirm not a bot) ويدوس «جزب تاني» حتى 6 مرات. vtype = MIME (مثلًا video/mp4 لمصدر محلي مباشر)"""
    adb(f"shell am force-stop {PKG}")
    # (v1581) autotr: التطبيق نفسه بيبدأ الترجمة لوحده عند فتح الفيديو (Player.kt:6276) — أضمن من صيد زرار «ترجم» اللي بيتخبّى مع الكروم في ملء الشاشة
    # مهم: VIEW عبر Main بيرمي الإكستراز (Main.kt:955 → playClip بيبني intent جديد) — للينكات المباشرة بنشغّل PlayerActivity بنفسها بإكسترا url + autotr
    if re.search(r"\.(mp4|m3u8|webm|mkv|mp3|m4a)(\?|$)", video):
        adb(f'shell am start -n {PKG}/com.tttt.subtitler.PlayerActivity --es url "{video}" --ez autotr true')
    else:
        adb(f'shell am start -a android.intent.action.VIEW -d "{video}"' + (f" -t {vtype}" if vtype else "") + " --ez autotr true" + f" {PKG}")
    for tries in range(6):
        time.sleep(15)
        dismiss_popups()
        d = dump()
        if find_node(d, "ما قدرتش") or find_node(d, "not a bot"):
            log("start_translation: حائط يوتيوب — محاولة إعادة " + str(tries + 1))
            click_any(["جزب تاني", "جرّب تاني", "حاول تاني", "Retry"], timeout=5)
            continue
        # بدء تلقائي ناجح: المحرك اشتغل (لحظي من اللوج) أو ملفات التقدم ظهرت
        st = engine_state()
        if st == "started":
            log("start_translation: المحرك اشتغل (من لوج التطبيق الداخلي)")
            return True
        if st.startswith("blocked"):
            log("start_translation: المحرك اتمنع — " + st)
            pull_session_log()
            return False
        if count_progress() > 0:
            log("start_translation: الترجمة بدأت تلقائيًا (autotr) — التقدم ظهر")
            return True
        # fallback: الزرار لو ظاهر (كروم مكشوف) — ولو لأ: دوسة نص الشاشة تكشفه وتعيد الفحص
        if find_node(d, "ترجم") or find_node(d, "Translate"):
            return click_any(["ترجم", "Translate", "ترجمة"], timeout=15)
        tap_frac(0.5, 0.5); time.sleep(2)
        dismiss_popups()
        d = dump()
        if find_node(d, "ترجم") or find_node(d, "Translate"):
            return click_any(["ترجم", "Translate", "ترجمة"], timeout=15)
    pull_session_log()
    return False


def main():
    req = {}
    try:
        req = json.load(open(os.environ.get("EMUREQ", "dev-tests/test-request.json"), encoding="utf-8"))
    except Exception:
        pass
    video = req.get("video", "https://youtu.be/aqz-KE-bpKQ")
    run_c = bool(os.environ.get("GEMINI_KEYS") or os.environ.get("GEMINI_KEY") or os.environ.get("GROQ_KEYS") or os.environ.get("GROQ_KEY")) and req.get("suite", "A") == "C"

    # ===== Suite A: إثبات حتمي لشاشة واحدة (رن أحمر عند أي فشل) =====
    if req.get("suite", "A") == "A":
        try:
            suite_proof()
        finally:
            pull_checklog("A")
            open(f"{OUT}/summary.txt", "w", encoding="utf-8").write("\n".join(LOG) + "\n")
        return
    # ===== Suite D: تدقيق الواجهة — مسار مستقل حتمي (من غير السموك القديم ولا مفاتيح) =====
    if req.get("suite") == "D":
        try:
            suite_audit()
        finally:
            pull_checklog("D")
            open(f"{OUT}/summary.txt", "w", encoding="utf-8").write("\n".join(LOG) + "\n")
        return
    # ===== Suite E: تبديل المحرك أثناء الترجمة + سلوك الأزرار =====
    if req.get("suite") == "E":
        report = []
        try:
            suite_e(req, report)
        finally:
            open(f"{OUT}/suite-e-report.md", "w", encoding="utf-8").write("\n".join(report) + "\n")
            pull_checklog("E")
            open(f"{OUT}/summary.txt", "w", encoding="utf-8").write("\n".join(LOG) + "\n")
        return
    adb(f"shell am force-stop {PKG}")
    adb(f"shell am start -n {PKG}/com.tttt.subtitler.MainActivity")
    ensure_app()
    for _ in range(3):
        dismiss_popups()
        time.sleep(2)
    time.sleep(4)
    ensure_app()
    shot("01_home")
    # التسميات ثنائية اللغة: لغة التطبيق Auto = لغة الجهاز (المحاكي إنجليزي فيطلع Browser/More/Settings)
    # التبويبات الداخلية أولًا — يوتيوب الأخير لأنه بيخرج من التطبيق (بيستهدف تلفزيون/يوتيوب خارجي)
    for cands, name in ((("المتصفح",), "02_browser"), (("ميديا",), "03_media"), (("سجل",), "04_history"), (("المزيد",), "05_more")):
        dismiss_popups()
        click_nav(list(cands))
        time.sleep(3)
        dismiss_popups()
        shot(name)
    # المزيد ← الإعدادات ← عام ← قسم تشيك لوج
    click_any(["الإعدادات", "Settings"])
    time.sleep(4)
    dismiss_popups()
    shot("06_settings")
    click_any(["عام", "General"])
    time.sleep(3)
    dismiss_popups()
    shot("07_general")
    if click_any(["تشيك لوج", "CheckLog", "Checklog", "Check log"], timeout=8):
        time.sleep(2)
        shot("08_checklog")
    ensure_app()
    dismiss_popups()
    click_nav(["يوتيوب"])
    time.sleep(4)
    shot("09_youtube")
    adb("shell input keyevent 4"); time.sleep(2)
    adb("shell input keyevent 4"); time.sleep(2)
    pull_checklog("A")

    # ===== Suite C: ترجمة حقيقية بالمفاتيح (فيديو قصير كامل + فيلم طويل بمراقبة) =====
    if run_c:
        short = req.get("video_short", "")
        vtype = req.get("video_type", "")
        monitor_min = int(req.get("monitor_minutes", 60))
        vs = int(req.get("video_start_sec", 0))
        if vs and not vtype:
            video = video + ("&" if "?" in video else "?") + "t=" + str(vs) + "s"
        log("Suite C: film offset %ds, monitor %dmin, short=%s" % (vs, monitor_min, "yes" if short else "skip"))
        if short:
            # 1) فيديو قصير: دورة كاملة من الأول للآخر (إثبات إن الترجمة بتكمل)
            shot("10_short_player")
            if not start_translation(short, vtype):
                fail("C: زرار الترجمة MISS على الفيديو القصير (حائط يوتيوب؟)")
            if foreground_pkg() != PKG:
                shot("10b_foreground_lost")
                fail("C: التطبيق مش في الفورجراوند بعد فتح الفيديو القصير — النجاح الزائف ممنوع")
            time.sleep(10)
            shot("11_short_translate")
            for i in range(6):
                time.sleep(30)
                dismiss_popups()
                shot(f"12_short_run_{i}")
            pull_checklog("Cshort")
        # 2) الفيلم الطويل: بدء الترجمة + مراقبة التقدم (تحميل موديل، أسطر مترجمة، تبديل مفاتيح، أخطاء)
        shot("20_film_player")
        if not start_translation(video, vtype):
            fail("C: زرار الترجمة MISS على الفيلم (حائط يوتيوب؟)")
        if foreground_pkg() != PKG:
            shot("20b_foreground_lost")
            fail("C: التطبيق مش في الفورجراوند بعد فتح الفيديو — النجاح الزائف ممنوع (سبب فشل جيميني 47038578535)")
        time.sleep(10)
        shot("21_film_translate_start")
        samples = max(1, (monitor_min + 4) // 5)
        for i in range(samples):
            time.sleep(300)
            dismiss_popups()
            shot(f"22_film_monitor_{i:02d}")
            adb("logcat -d -t 200 | grep -iE 'gemini|groq|engine|translate|whisper|moonshine|sensevoice' >> " + OUT + "/film-engine.log 2>/dev/null || true")
        # مانع النجاح الزائف: صفر أسطر مترجمة بعد كل مدة المراقبة = فشل صريح (جيميني 47038578535 عدّى success من غير ولا سطر)
        n_subs = count_subs()
        log("Suite C: أسطر مترجمة بعد المراقبة = %d" % n_subs)
        if n_subs == 0:
            shot("29_no_subs")
            fail("C: صفر أسطر مترجمة بعد %d دقيقة مراقبة — النجاح الزائف ممنوع" % (samples * 5))
        # سحب ملفات تقدم الترجمة (subs بأصلها وترجمتها) للمقارنة بالمرجع
        run(f"mkdir -p {OUT}/progress")
        adb("root", timeout=20)
        time.sleep(2)
        dirs = adb(f"shell ls -d /data/data/{PKG}/files/progress* 2>/dev/null").split()
        for d in dirs:
            run(f"adb pull {d} {OUT}/progress/", timeout=120)
        # (v1589) أدلة تشخيص التفريغ: اللوج الداخلي (مابيظهرش في logcat — film-engine.log طلع فاضي في 47101702921) + آخر مقطع اترفع (m4a + الأصل wav لو test_keep_audio مفعّل)
        run(f"adb pull /data/data/{PKG}/files/session_log.txt {OUT}/session_log.txt", timeout=60)
        run(f"adb pull /data/data/{PKG}/files/last_chunk.m4a {OUT}/last_chunk.m4a", timeout=60)
        run(f"adb pull /data/data/{PKG}/files/last_chunk.wav {OUT}/last_chunk.wav", timeout=60)
        # (v1589) مانع النجاح الزائف ٢: انهيار التفريغ — run 47101702921 عدّى success بعشرين سطر «you» متطابق (سطر لكل باتش)
        origs = []
        for root, _dn, pfs in os.walk(OUT + "/progress"):
            for fn in pfs:
                if fn.endswith(".json"):
                    try:
                        origs += [(s.get("o") or "").strip() for s in (json.load(open(os.path.join(root, fn), encoding="utf-8")).get("subs") or [])]
                    except Exception:
                        pass
        if len(origs) >= 5:
            top, topn = Counter(origs).most_common(1)[0]
            log("Suite C: أصول مميزة = %d/%d (الأكثر: %r ×%d)" % (len(set(origs)), len(origs), top[:40], topn))
            if topn * 5 >= len(origs) * 3:
                shot("29_collapse")
                fail("C: انهيار تفريغ — %d/%d سطر نفس النص %r" % (topn, len(origs), top[:40]))
        pull_checklog("Cfilm")
    else:
        log("Suite C skipped: no engine keys or suite=A")

    # ===== Suite D: UI audit — كل زرار بيتداس وبيتحقق إن ليه تأثير + كشف الأزرار المتغطية =====
    if req.get("suite", "A") == "D":
        suite_audit()

    # فحص كراشات
    crashes = run("adb logcat -d | grep -c FATAL")
    log("FATAL count in logcat: " + crashes.strip())
    open(f"{OUT}/summary.txt", "w", encoding="utf-8").write("\n".join(LOG) + "\n")
    print("EMUTEST DONE")

main()
