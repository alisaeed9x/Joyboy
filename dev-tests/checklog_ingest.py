#!/usr/bin/env python3
# (v15.79) بيلمّ جلسات التشيك لوج المسحوبة من المحاكي، يحفظها في testlog/sessions/، يشغّل المقارنة، ويكمّت النتيجة.
import glob, os, shutil, subprocess, datetime

def run(c):
    r = subprocess.run(c, shell=True, capture_output=True, text=True)
    print(r.stdout[-2000:]); print(r.stderr[-1000:], file=sys.stderr) if r.returncode else None
    return r.returncode

import sys
sessions = []
lines = []
for f in sorted(glob.glob("emu-out/checklog-*/checklog-*.jsonl")):
    lines += [l for l in open(f, encoding="utf-8", errors="replace") if l.strip().startswith("{")]

if not lines:
    print("no checklog pulled — nothing to ingest")
    sys.exit(0)

# تطهير: ممنوع أي قيمة مفتاح في الكوميت (الريبو public) — نفس منطق sanitize_out
sys.path.insert(0, "dev-tests")
try:
    from sanitize_out import secret_vals, clean_text
    lines = [clean_text(l, secret_vals()) for l in lines]
except Exception as e:
    print("sanitize import failed, blocking commit:", e)
    sys.exit(1)

os.makedirs("testlog/sessions", exist_ok=True)
name = "testlog/sessions/emu-" + datetime.datetime.utcnow().strftime("%Y%m%d-%H%M%S") + ".jsonl"
with open(name, "w", encoding="utf-8") as f:
    f.write("\n".join(lines) + "\n")
print("session saved: " + name + f" ({len(lines)} lines)")

run(f"python3 dev-tests/checklog_compare.py {name}")

run('git config user.name "joyboy-bot"; git config user.email "bot@users.noreply.github.com"')
run("git add testlog/")
run('git commit -m "testlog: emulator session" || true')
for _push_try in range(3):   # رنات المحركات بالتوازي بتكمّت مع بعض: rebase وإعادة محاولة
    if run("git push") == 0:
        break
    run("git pull --rebase")
