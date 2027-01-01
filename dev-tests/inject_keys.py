#!/usr/bin/env python3
# (v15.79) حقن مفاتيح المحركات في SharedPreferences بتاع البرنامج على المحاكي (root) — من غير كتابة يدوية.
# القيم بتيجي من env (GitHub secrets) ومش بتتطبع.
import json, os, re, subprocess, sys

P = "/data/data/com.tttt.joyboy/shared_prefs/p.xml"
# plural multiline secret preferred (one key per line); single-key secret is the fallback
KEYS = {"GEMINI": "e.gemini.keys", "GROQ": "e.groq.keys"}

def collect(prefix):
    multi = os.environ.get(prefix + "_KEYS", "")
    single = os.environ.get(prefix + "_KEY", "")
    vals = [k.strip() for k in (multi or single).splitlines() if k.strip()]
    # المحاكي ضعيف: كل مفتاح ترانسكريبشن = عامل فك صوت متوازي (MediaCodec)، و٤ عمال بيجوّعوا المعالج
    # فكل الباتشات بتعدّي مهلة «فك الصوت أخد وقت طويل». مفتاحين كحد أقصى = عامل واحد + مفتاح ترجمة (وفيه مجال لتبديل مفتاح).
    return "\n".join(vals[:2])

def run(c):
    return subprocess.run(c, shell=True, capture_output=True, text=True)

def esc(s):
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

r = run(f"adb pull {P} /tmp/p.xml")
xml = ""
if r.returncode == 0:
    xml = open("/tmp/p.xml", encoding="utf-8", errors="replace").read()
if "<map" not in xml:
    xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n</map>\n"

# تثبيت لغة التطبيق عربي + تخطي شيت اللغة (I18n.kt: app_lang/lang_chosen) + تثبيت المحرك لو محدد في test-request
FIXED = {"app_lang": "ar", "onboarded_v1": "1", "lang_chosen": "1"}
try:
    _req = json.load(open(os.environ.get("EMUREQ", "dev-tests/test-request.json"), encoding="utf-8"))
    eng = _req.get("engine", "")
    if eng:
        FIXED["engine_id"] = eng
    # (v1589) prefs إضافية من ملف الطلب (مثل test_keep_audio لسحب الصوت المرفوع) — قيم الاختبار بس
    for _k, _v in (_req.get("prefs") or {}).items():
        FIXED[_k] = str(_v)
except Exception:
    pass

n = 0
for pref, v in list(FIXED.items()):
    tag = f'<string name="{pref}">{esc(v)}</string>'
    if f'name="{pref}"' in xml:
        xml = re.sub(r'<string name="%s">[^<]*</string>' % re.escape(pref), tag, xml)
    else:
        xml = xml.replace("</map>", "    " + tag + "\n</map>")
    n += 1
for prefix, pref in KEYS.items():
    v = collect(prefix)
    if not v:
        continue
    tag = f'<string name="{pref}">{esc(v)}</string>'
    if f'name="{pref}"' in xml:
        xml = re.sub(r'<string name="%s">[^<]*</string>' % re.escape(pref), tag, xml)
    else:
        xml = xml.replace("</map>", "    " + tag + "\n</map>")
    n += 1
    print(f"{prefix}: {len(v.splitlines())} key(s)")

open("/tmp/p.xml", "w", encoding="utf-8").write(xml)
run("adb shell mkdir -p /data/data/com.tttt.joyboy/shared_prefs")
run(f"adb push /tmp/p.xml {P}")
# (إصلاح جذري) الملكية لازم ترجع للتطبيق مش root: adb push بيخلي الملف root:root والمجلد بيتعمل root برضه لو التطبيق ما اتشغّلش قبل كده —
# ساعتها SharedPreferences مش بيقدر يقرى الملف (يبدأ فاضي) ولا يكتب في المجلد (فشل صامت)، فالمفاتيح المحقونة بتضيع والمحرك يتمنع بـ (key)
run("adb shell chown -R $(adb shell stat -c %u:%g /data/data/com.tttt.joyboy) /data/data/com.tttt.joyboy/shared_prefs")
run("adb shell chmod 660 " + P)
print(f"injected {n} key pref(s)")
