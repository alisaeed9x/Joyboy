#!/usr/bin/env bash
# (v1597) اختبار تنزيل OCR طرف-لطرف في CI — نفس روابط وأحجام ToolBox.kt (OCR_ID) من غير هاردكود:
# ١) probe بالحجم الكلي (Range bytes=0-0 ← Content-Range) — نفس probeLen الجديد في ModelDl
# ٢) تنزيل أول ٤٠٪ بس (محاكاة فشل منتصف التنزيل اللي اشتكى منه علي)
# ٣) استكمال بالـRange (نفس مسار resume في التطبيق) والتحقق: الحجم النهائي = الكلي = ≥ minBytes
# أي فشل = exit 1 (الخطوة مانعة). بيثبت إن السيرفرات بتدعم الاستكمال وإن الحد الأدنى مضبوط.
set -u
SRC="app/src/main/java/com/tttt/subtitler/ToolBox.kt"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

# استخراج أجزاء OCR من الكتالوج نفسه
python3 - "$SRC" "$TMP/parts.tsv" <<'PY'
import re, sys
src = open(sys.argv[1], encoding='utf-8').read()
start = src.index('ModelDl.Entry(OCR_ID')
end = src.index('ModelDl.Entry(', start + 20)
block = src[start:end]
parts = re.findall(r'ModelDl\.Part\("([^"]+)",\s*"([^"]+)",\s*([\d_]+)L', block)
if len(parts) < 5:
    print(f"FATAL: OCR parts parsed = {len(parts)} (<5) — الكتالوج اتغيّر؟", file=sys.stderr)
    sys.exit(2)
with open(sys.argv[2], 'w', encoding='utf-8') as f:
    for url, name, mn in parts:
        f.write(f"{url}\t{name}\t{mn.replace('_','')}\n")
print(f"parsed {len(parts)} OCR parts from ToolBox.kt")
PY
[ -s "$TMP/parts.tsv" ] || exit 2

fail=0
while IFS=$'\t' read -r url name minb; do
  echo "=== $name (minBytes=$minb)"
  # ١) الحجم الكلي من Content-Range
  cr="$(curl -fsSL -o /dev/null -D - -r 0-0 "$url" 2>/dev/null | tr -d '\r' | grep -i '^content-range:' || true)"
  total="$(printf '%s' "$cr" | sed -n 's|.*/\([0-9][0-9]*\).*|\1|p')"
  if [ -z "$total" ]; then
    # fallback: Content-Length من HEAD
    total="$(curl -fsSIL "$url" 2>/dev/null | tr -d '\r' | grep -i '^content-length:' | tail -1 | awk '{print $2}')"
  fi
  if [ -z "$total" ] || [ "$total" -le 0 ]; then echo "FAIL $name: مفيش حجم كلي (لا Range ولا HEAD)"; fail=1; continue; fi
  echo "  total=$total"
  if [ "$total" -lt "$minb" ]; then echo "FAIL $name: الحجم الكلي $total أصغر من minBytes=$minb"; fail=1; continue; fi
  # ٢) أول ٤٠٪
  cut=$(( total * 2 / 5 ))
  curl -fsSL -r "0-$cut" -o "$TMP/p.bin" "$url" || { echo "FAIL $name: تنزيل الجزء الأول فشل"; fail=1; continue; }
  got="$(stat -c %s "$TMP/p.bin")"
  if [ "$got" -ne $((cut + 1)) ]; then echo "FAIL $name: الجزء الأول $got != $((cut + 1)) (السيرفر مش بيحترم Range؟)"; fail=1; continue; fi
  echo "  partial=$got (توقف منتصف التنزيل متصنع)"
  # ٣) استكمال
  curl -fsSL -C - -o "$TMP/p.bin" "$url" || { echo "FAIL $name: الاستكمال فشل"; fail=1; continue; }
  got="$(stat -c %s "$TMP/p.bin")"
  if [ "$got" -ne "$total" ]; then echo "FAIL $name: بعد الاستكمال $got != $total"; fail=1; continue; fi
  echo "  PASS $name ($got بايت — استكمال سليم)"
done < "$TMP/parts.tsv"

if [ "$fail" -ne 0 ]; then echo "OCR_DOWNLOAD_TEST: FAILED"; exit 1; fi
echo "OCR_DOWNLOAD_TEST: ALL PASS"
