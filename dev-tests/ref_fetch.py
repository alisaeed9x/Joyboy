#!/usr/bin/env python3
# (v15.81) مراجع مقارنة بديلة من ملف الطلب: ref_ja_url (الأصل) + ref_ar_url (الترجمة المرجعية).
# بينزّلهم (SRT أو VTT — VTT بتتحوّل) ويكتبهم فوق dev-tests/reference-*.srt في نسخة CI (مساحة عمل مؤقتة).
# الاستخدام: ref_fetch.py [path-to-request.json] — بدون ref_*_url في الطلب بيخرج من غير ما يلمس حاجة.
import json, os, re, subprocess, sys

def vtt_to_srt(txt):
    txt = txt.replace("\r\n", "\n")
    txt = re.sub(r"^WEBVTT[^\n]*\n", "", txt)
    txt = re.sub(r"(?m)^NOTE[^\n]*(\n[^\n]*)*?(?=\n\n|\Z)", "", txt)  # ملاحظات VTT
    txt = re.sub(r"(\d{2}:\d{2}:\d{2})\.(\d{3})", r"\1,\2", txt)     # نقطة VTT ← فاصلة SRT
    blocks = [b for b in re.split(r"\n\s*\n", txt) if "-->" in b]
    out = []
    for i, b in enumerate(blocks, 1):
        lines = [l for l in b.splitlines() if l.strip()]
        lines = [l for l in lines if "-->" in l or not l.strip().isdigit()]  # شيل أرقام cues القديمة
        if not any("-->" in l for l in lines):
            continue
        out.append(str(i) + "\n" + "\n".join(lines))
    return "\n\n".join(out) + "\n"

def main():
    req_path = (sys.argv[1] if len(sys.argv) > 1 and sys.argv[1] else os.environ.get("EMUREQ", "dev-tests/test-request.json"))
    try:
        req = json.load(open(req_path, encoding="utf-8"))
    except Exception:
        return
    for key, dest in (("ref_ja_url", "dev-tests/reference-ja.srt"), ("ref_ar_url", "dev-tests/reference-ar.srt")):
        u = req.get(key)
        if not u:
            continue
        raw = "/tmp/ref_fetch_raw.txt"
        subprocess.run(["curl", "-sL", u, "-o", raw, "--max-time", "120"], check=True)
        txt = open(raw, encoding="utf-8", errors="replace").read()
        if "WEBVTT" in txt[:300]:
            txt = vtt_to_srt(txt)
        open(dest, "w", encoding="utf-8").write(txt)
        print("ref_fetch: %s ← %s (%d حرف)" % (dest, u[:80], len(txt)))

if __name__ == "__main__":
    main()
