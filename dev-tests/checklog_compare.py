#!/usr/bin/env python3
# مقارنة تشيك لوج بين النسخ: بياخد ملف جلسة JSONL ويحدّث testlog/history.json ويطبع ملخص عربي.
# الاستخدام: python3 dev-tests/checklog_compare.py <session.jsonl>
import json, sys, os

def main():
    if len(sys.argv) < 2:
        print("usage: checklog_compare.py <session.jsonl>"); return 2
    session_path = sys.argv[1]
    hist_path = os.path.join(os.path.dirname(__file__), "..", "testlog", "history.json")
    hist = {}
    if os.path.exists(hist_path):
        with open(hist_path, encoding="utf-8") as f:
            try: hist = json.load(f)
            except Exception: hist = {}
    ver = "?"
    checks = {}
    with open(session_path, encoding="utf-8") as f:
        for ln in f:
            ln = ln.strip()
            if not ln.startswith("{"): continue
            try: e = json.loads(ln)
            except Exception: continue
            ver = e.get("v", ver)
            if e.get("kind") != "check" or not e.get("id"): continue
            checks[e["id"]] = e  # آخر نتيجة لكل فحص في الجلسة
    fixed, broken, still_bad, still_ok, new = [], [], [], [], []
    for cid, e in sorted(checks.items()):
        ok = bool(e.get("ok"))
        prev = hist.get(cid, {}).get("last")
        label = e.get("btn") or cid
        if prev is None:
            new.append((label, ok))
        else:
            pok = bool(prev.get("ok"))
            if ok and not pok: fixed.append(label)
            elif not ok and pok: broken.append((label, e.get("act", "")))
            elif not ok: still_bad.append((label, e.get("act", "")))
            else: still_ok.append(label)
        h = hist.setdefault(cid, {"btn": e.get("btn", ""), "exp": e.get("exp", ""), "per_ver": {}})
        h["btn"] = e.get("btn", h["btn"]); h["exp"] = e.get("exp", h["exp"])
        h["per_ver"][ver] = {"ok": ok, "act": e.get("act", "")}
        h["last"] = {"ver": ver, "ok": ok, "act": e.get("act", "")}
    with open(hist_path, "w", encoding="utf-8") as f:
        json.dump(hist, f, ensure_ascii=False, indent=2)
    print("== مقارنة التشيك لوج · نسخة %s (%d فحص) ==" % (ver, len(checks)))
    for l in fixed: print("✅ اتصلح: " + l)
    for l, a in broken: print("🔴 اتكسر: " + l + " — " + a)
    for l, a in still_bad: print("⚠ لسه بايظ: " + l + " — " + a)
    for l in still_ok: print("🟢 لسه شغال: " + l)
    for l, ok in new: print(("🆕 جديد ✅: " if ok else "🆕 جديد ❌: ") + l)
    return 1 if broken else 0

if __name__ == "__main__":
    sys.exit(main())
