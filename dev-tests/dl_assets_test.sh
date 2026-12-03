#!/bin/bash
# (v1600) مركز التحميلات بالتصميم المعتمد — أصول PNG من حزمة علي. اختبار مانع:
# ١) ملفات mc_* الـ12 موجودة وPNG سليمة (magic bytes) ٢) كل R.drawable.mc_* مذكور في ModelCenterUi.kt له ملف
# ٣) ممنوع SVG في res نهائيًا (قاعدة علي: PNG بس) ٤) حد أقصى للأحجام (٦٠KB للأيقونات، ٣٠٠KB للماسكوت/الفاضية) — ميزانية الـAPK
set -u
cd "$(dirname "$0")/.."
RES=app/src/main/res/drawable-nodpi
fail=0
for f in mc_moon mc_sakura mc_equalizer mc_abc mc_ocr mc_storage mc_mic mc_karaoke mc_punct mc_vad mc_mascot mc_empty; do
  p="$RES/$f.png"
  if [ ! -f "$p" ]; then echo "MISSING $p"; fail=1; continue; fi
  head -c8 "$p" | grep -q $'\x89PNG' || { echo "NOT-PNG $p"; fail=1; }
  sz=$(stat -c%s "$p")
  case "$f" in mc_mascot|mc_empty) lim=307200;; *) lim=61440;; esac
  [ "$sz" -le "$lim" ] || { echo "TOO-BIG $p ${sz}>${lim}"; fail=1; }
done
for r in $(grep -o 'R\.drawable\.mc_[a-z_]*' app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt | sed 's/.*\.//' | sort -u); do
  [ -f "$RES/$r.png" ] || { echo "CODE-REF-MISSING $r"; fail=1; }
done
n=$(find app/src/main/res -name '*.svg' | wc -l)
[ "$n" -eq 0 ] || { echo "SVG-FOUND $n"; fail=1; }
if [ "$fail" -eq 0 ]; then echo "OK dl assets (12 PNG, refs resolve, no SVG, sizes in budget)"; else echo "FAIL dl assets"; exit 1; fi
