#!/usr/bin/env python3
# (v15.79) مقارنة ترجمة البرنامج بالمرجع: dev-tests/reference-ja.srt (أصلي) + reference-ar.srt (ترجمة مرجعية).
# بيسحب ملفات progress بتاعة البرنامج (filesDir/progress*/<key>.json) ويطابق الأسطر بالتوقيت (±2.5 ثانية)
# ويطلع تقرير: تغطية، تشابه نصي (difflib) للترجمة وللأصل، وأحسن/أسوأ أمثلة.
# الاستخدام: srt_compare.py <progress_dir_or_json>... — بيطبع ملخص ويكتب emu-out/compare-report.md
import difflib, glob, json, os, re, sys

REF_JA = "dev-tests/reference-ja.srt"
REF_AR = "dev-tests/reference-ar.srt"
TOL = 2.5

def parse_srt(path):
    txt = open(path, encoding="utf-8", errors="replace").read().replace("\r\n", "\n")
    cues = []
    for block in re.split(r"\n\s*\n", txt):
        m = re.search(r"(\d+):(\d+):(\d+)[,.](\d+)\s*-->\s*(\d+):(\d+):(\d+)[,.](\d+)", block)
        if not m:
            continue
        g = [int(x) for x in m.groups()]
        start = g[0]*3600 + g[1]*60 + g[2] + g[3]/1000
        end = g[4]*3600 + g[5]*60 + g[6] + g[7]/1000
        text = " ".join(l for l in block.splitlines()[1:] if l.strip() and "-->" not in l)
        cues.append((start, end, text.strip()))
    return cues

def norm(s):
    s = re.sub(r"[\u064B-\u065F\u0670]", "", s or "")  # تشكيل
    s = re.sub(r"[أإآ]", "ا", s)
    s = re.sub(r"[^\w\s]", " ", s, flags=re.UNICODE)
    return re.sub(r"\s+", " ", s).strip()

def sim(a, b):
    a, b = norm(a), norm(b)
    if not a or not b:
        return 0.0
    return difflib.SequenceMatcher(None, a, b).ratio()

def nearest(cues, t):
    best, bd = None, 1e9
    for c in cues:
        d = abs(c[0] - t)
        if d < bd:
            best, bd = c, d
    return best if bd <= TOL else None

def main():
    targets = []
    for arg in sys.argv[1:]:
        if os.path.isdir(arg):
            targets += sorted(glob.glob(os.path.join(arg, "**", "*.json"), recursive=True))   # السحب بينزل متداخل (progress/progress/*.json) — دوّر في العمق كمان
        else:
            targets.append(arg)
    if not targets:
        print("no progress json found - nothing to compare")
        return
    ja = parse_srt(REF_JA) if os.path.exists(REF_JA) else []
    ar = parse_srt(REF_AR) if os.path.exists(REF_AR) else []
    lines = ["# تقرير مقارنة الترجمة بالمرجع\n"]
    for path in targets:
        try:
            data = json.load(open(path, encoding="utf-8"))
        except Exception as e:
            print("skip", path, e)
            continue
        subs = data.get("subs", [])
        done = data.get("done", [])
        label = os.path.basename(os.path.dirname(path)) + "/" + os.path.basename(path)
        tsims, osims, matched, samples = [], [], 0, []
        for s in subs:
            start = s.get("s", 0)
            trans, orig = s.get("t", ""), s.get("o", "")
            if not trans.strip():
                continue
            ref_ar = nearest(ar, start)
            ref_ja = nearest(ja, start)
            if ref_ar:
                matched += 1
                r = sim(trans, ref_ar[2])
                tsims.append(r)
                samples.append((r, orig[:80], trans[:80], ref_ar[2][:80]))
            if ref_ja and orig.strip():
                osims.append(sim(orig, ref_ja[2]))
        cov_window = ""
        if done and ar:
            lo = min(r[0] for r in done); hi = max(r[1] for r in done)
            ref_in = [c for c in ar if lo <= c[0] <= hi]
            got_in = [s for s in subs if s.get("t", "").strip() and lo <= s.get("s", 0) <= hi]
            cov_window = f" | تغطية النافذة المنجزة ({lo/60:.0f}-{hi/60:.0f}د): {len(got_in)}/{len(ref_in)}"
        n = len(tsims)
        avg = sum(tsims)/n if n else 0
        good = sum(1 for x in tsims if x >= 0.7)
        oavg = sum(osims)/len(osims) if osims else 0
        lines.append(f"\n## {label}")
        lines.append(f"- أسطر مترجمة: {sum(1 for s in subs if s.get('t','').strip())} | متطابقة مع المرجع بالتوقيت: {matched}{cov_window}")
        lines.append(f"- متوسط التشابه مع المرجع العربي: {avg:.2f} (≥0.7: {good}/{n})")
        if osims:
            lines.append(f"- متوسط تشابه الأصل مع الياباني (جودة التفريغ): {oavg:.2f}")
        samples.sort(key=lambda x: x[0])
        lines.append("\nأسوأ 3 أمثلة:")
        for r, o, t, a in samples[:3]:
            lines.append(f"- ({r:.2f}) أصل: {o} | برنامجنا: {t} | مرجع: {a}")
        lines.append("\nأحسن 3 أمثلة:")
        for r, o, t, a in samples[-3:]:
            lines.append(f"- ({r:.2f}) أصل: {o} | برنامجنا: {t} | مرجع: {a}")
        print(f"{label}: n={n} avg_ar={avg:.2f} avg_ja={oavg:.2f}{cov_window}")
    os.makedirs("emu-out", exist_ok=True)
    open("emu-out/compare-report.md", "w", encoding="utf-8").write("\n".join(lines) + "\n")

main()
