#!/usr/bin/env python3
# (v15.79) حقن مفاتيح المحركات في SharedPreferences بتاع البرنامج على المحاكي (root) — من غير كتابة يدوية.
# القيم بتيجي من env (GitHub secrets) ومش بتتطبع.
import os, re, subprocess, sys

P = "/data/data/com.tttt.joyboy/shared_prefs/p.xml"
# plural multiline secret preferred (one key per line); single-key secret is the fallback
KEYS = {"GEMINI": "e.gemini.keys", "GROQ": "e.groq.keys"}

def collect(prefix):
    multi = os.environ.get(prefix + "_KEYS", "")
    single = os.environ.get(prefix + "_KEY", "")
    vals = [k.strip() for k in (multi or single).splitlines() if k.strip()]
    return "\n".join(vals)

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

n = 0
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
run("adb shell chmod 660 " + P)
print(f"injected {n} key pref(s)")
