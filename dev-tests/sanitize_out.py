#!/usr/bin/env python3
# (v15.79) منع تسرب المفاتيح في أي مخرجات بتترفع (artifact) أو بتتكمّت على الريبو العام:
# بيطمس القيم الفعلية (من env) وأنماط مفاتيح جوجل (AIza...) وجروك (gsk_...) في كل ملف نصي تحت المجلد.
import os, re, sys

PAT = [re.compile(r"AIza[0-9A-Za-z_\-]{20,}"), re.compile(r"gsk_[0-9A-Za-z]{20,}")]

def secret_vals():
    out = []
    for e in ("GEMINI_KEYS", "GEMINI_KEY", "GROQ_KEYS", "GROQ_KEY"):
        for k in os.environ.get(e, "").splitlines():
            k = k.strip()
            if len(k) >= 8:
                out.append(k)
    return out

def clean_text(t, secrets):
    for s in secrets:
        t = t.replace(s, "***")
    for p in PAT:
        t = p.sub("***", t)
    return t

def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "emu-out"
    secrets = secret_vals()
    n = 0
    for dp, _, fs in os.walk(root):
        for f in fs:
            p = os.path.join(dp, f)
            try:
                t = open(p, "rb").read().decode("utf-8")
            except Exception:
                continue   # مش ملف نصي (سكرينشوت مثلاً)
            c = clean_text(t, secrets)
            if c != t:
                open(p, "w", encoding="utf-8").write(c)
                n += 1
    print(f"sanitized {n} file(s) under {root}")

main()
