#!/usr/bin/env bash
# (v1598) بوابة ترجمة الواجهة — بطلب علي: كل نص عربي هاردكود يتعرض بكل اللغات الـ30.
# الجزء الأول (ثابت): يتأكد إن ماكينة الترجمة التلقائية موجودة ومتوصلة (لوحدها ما يكفيش).
# الجزء التاني (حي): يترجم عيّنة نصوص عربية حقيقية من الكود بنفس endpoint جوجل المجاني
# ويتأكد إن الناتج نص غير عربي غير فاضي — إثبات إن خط الترجمة شغال آخر لآخر. ما اتجرّبش على جهاز.
set -uo pipefail
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
fail=0

echo '== [1/2] فحوص ثابتة: ماكينة i18n موجودة ومتوصلة =='
for pat in 'GFreeTr.translate' 'pending' 'startWorker' 'refreshAll' 'enqueue'; do
  if grep -q "$pat" "$SRC/I18n.kt"; then echo "OK: I18n.kt فيه $pat"; else echo "MISSING: I18n.kt ناقصه $pat"; fail=1; fi
done
if grep -q 'I18n.hook' "$SRC/Icons.kt"; then echo 'OK: هوك IconTextView.setText متوصل'; else echo 'MISSING: هوك IconTextView'; fail=1; fi
if grep -q 'I18n.install' "$SRC/JoyApp.kt"; then echo 'OK: I18n.install متسجّل في التطبيق'; else echo 'MISSING: I18n.install'; fail=1; fi
if grep -q 'fun translate' "$SRC/GFreeTr.kt"; then echo 'OK: GFreeTr.translate موجود'; else echo 'MISSING: GFreeTr.translate'; fail=1; fi
[ "$fail" -ne 0 ] && { echo 'I18N-STATIC-FAIL'; exit 1; }

echo '== [2/2] فحص حي: ترجمة عيّنة حقيقية عبر endpoint جوجل المجاني =='
# عيّنة ثابتة deterministic: أول 6 نصوص عربية قصيرة نظيفة (بلا متغيرات/إيموجي) من ملفات الواجهة
mapfile -t S < <(python3 - "$SRC" <<'PYEOF'
import glob, re, sys
src = sys.argv[1]
out = set()
pat = re.compile(r'"([^"\\]*[؀-ۿ][^"\\]*)"')
clean = re.compile(r'^[؀-ۿ ،؟]{4,40}$')
for f in glob.glob(src + '/*Ui.kt'):
    try:
        t = open(f, encoding='utf-8', errors='replace').read()
    except OSError:
        continue
    for m in pat.finditer(t):
        s = m.group(1)
        if clean.match(s):
            out.add(s)
for s in sorted(out)[:6]:
    print(s)
PYEOF
)
[ "${#S[@]}" -ge 3 ] || { echo 'SAMPLE-FAIL: نصوص العيّنة أقل من 3'; exit 1; }
echo "العيّنة (${#S[@]} نص):"; printf '  - %s\n' "${S[@]}"

tr_one() { # $1=text $2=tl → يطبع الترجمة أو لا شيء
  local q body resp
  q=$(python3 -c 'import sys,urllib.parse;print(urllib.parse.quote(sys.argv[1]))' "$1")
  body="client=gtx&sl=auto&tl=$2&dt=t&q=$q"
  for t in 1 2 3; do
    resp=$(curl -sS -m 25 -X POST 'https://translate.googleapis.com/translate_a/single' \
      -H 'Content-Type: application/x-www-form-urlencoded; charset=UTF-8' \
      -H 'User-Agent: Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36' \
      --data "$body" 2>/dev/null) && [ -n "$resp" ] && break
    sleep $((t*3))
  done
  [ -n "${resp:-}" ] || return 1
  python3 -c '
import sys, json
try:
    segs = json.loads(sys.argv[1])[0] or []
    print("".join((s[0] or "") for s in segs).strip())
except Exception:
    sys.exit(1)' "$resp"
}

live_fail=0
for tl in en fr ja; do
  ok=0
  for s in "${S[@]}"; do
    out=$(tr_one "$s" "$tl") || out=''
    if [ -n "$out" ] && ! printf '%s' "$out" | grep -qP '\p{Arabic}'; then ok=$((ok+1)); else echo "TR-MISS [$tl]: «$s» → «$out»"; fi
  done
  need=$(( ${#S[@]} * 2 / 3 ))
  echo "لغة $tl: $ok/${#S[@]} نجحت (المطلوب ≥ $need)"
  [ "$ok" -ge "$need" ] || live_fail=1
done
# (v1900 — بقرار علي عبر الوكيل) الفحص الحي بيروح على endpoint جوجل المجاني، وبيترفض (429/حجب)
# لما البناءات تتكرر في وقت قصير — فبقى **تحذير** مش فشل. الفحوص الثابتة فوق لسه بتفشّل البناء زي ما هي.
if [ "$live_fail" -ne 0 ]; then
  echo '::warning title=I18N-LIVE-RATE-LIMITED::فحص الترجمة الحي ماكملش (endpoint جوجل المجاني) — تحذير مش فشل؛ الفحوص الثابتة عدّت'
  echo 'I18N-LIVE-WARN (الفحوص الثابتة عدّت · الفحص الحي ماكملش)'
  exit 0
fi
echo 'I18N-PIPELINE-OK'
