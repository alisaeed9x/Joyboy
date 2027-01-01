#!/usr/bin/env bash
# (v1599) بوابة أداة الكاريوكي (UVR-MDX-NET-KARA) — بند من باتش علي (أداة ١ المعتمدة).
# ثابت: الجسر SepLib في svbridge + التسجيل في مركز التحميلات + الربط في المشغّل + المانيفست.
# حي: رابط الموديل شغال وحجمه ≥ 29MB (probe بنفس أسلوب اختبار OCR — Range 0-0). ما اتجرّبش على جهاز.
set -uo pipefail
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
CPP=app/src/main/cpp/svbridge.cpp
fail=0

echo '== [1/2] فحوص ثابتة =='
for pat in 'Java_com_tttt_subtitler_SepLib_nLoad' 'Java_com_tttt_subtitler_SepLib_nRun' 'SherpaOnnxCreateOfflineSourceSeparation' 'SherpaOnnxOfflineSourceSeparationProcess' 'SherpaOnnxDestroySourceSeparationOutput'; do
  if grep -q "$pat" "$CPP"; then echo "OK: svbridge فيه $pat"; else echo "MISSING في svbridge: $pat"; fail=1; fi
done
for pat in 'object SepLib' 'KARA_ID = "tool-kara"' 'UVR_MDXNET_KARA.onnx' 'source-separation-models' 'fun handle()' 'fun run('; do
  if grep -q "$pat" "$SRC/KaraokeTool.kt"; then echo "OK: KaraokeTool فيه $pat"; else echo "MISSING في KaraokeTool: $pat"; fail=1; fi
done
if grep -q 'KaraokeTool.KARA_ID' "$SRC/ToolBox.kt"; then echo 'OK: الكاريوكي متسجّل في مركز التحميلات'; else echo 'MISSING: تسجيل المركز'; fail=1; fi
if grep -q '"kara"' "$SRC/ToolBox.kt"; then echo 'OK: زرار الجرّب متسجّل'; else echo 'MISSING: tester kara'; fail=1; fi
if grep -q 'karaokeMenu' "$SRC/Player.kt"; then echo 'OK: قايمة الكاريوكي في المشغّل'; else echo 'MISSING: karaokeMenu في Player'; fail=1; fi
if grep -q '^com/tttt/subtitler/KaraokeTool.kt$' app/kt_manifest.txt; then echo 'OK: المانيفست'; else echo 'MISSING: kt_manifest'; fail=1; fi
# الجسر لازم يفضل صغير (الكيلوبايتات) — ممنوع يتضمّن موديلات أو مكتبات
sz=$(wc -c < "$CPP")
echo "حجم svbridge.cpp: $sz بايت"
[ "$sz" -lt 60000 ] || { echo 'FAIL: svbridge اتنفخ'; fail=1; }
[ "$fail" -ne 0 ] && { echo 'KARA-STATIC-FAIL'; exit 1; }

echo '== [2/2] فحص حي: رابط الموديل وحجمه =='
URL='https://github.com/k2-fsa/sherpa-onnx/releases/download/source-separation-models/UVR_MDXNET_KARA.onnx'
size=''
for t in 1 2 3; do
  # نفس أسلوب v1597: لو HEAD مابيرجّعش طول بنستقصي بـ Range 0-0 (Content-Range)
  size=$(curl -sIL -m 30 "$URL" | grep -i '^content-length:' | tail -1 | tr -d '\r' | awk '{print $2}')
  if [ -z "${size:-}" ] || [ "$size" -le 0 ] 2>/dev/null; then
    size=$(curl -s -m 30 -H 'Range: bytes=0-0' -o /dev/null -D - "$URL" | grep -i '^content-range:' | tail -1 | sed 's|.*/||' | tr -d '\r')
  fi
  [ -n "${size:-}" ] && [ "$size" -gt 0 ] 2>/dev/null && break
  sleep $((t*3))
done
echo "حجم الموديل الحي: ${size:-مجهول} بايت"
if [ -n "${size:-}" ] && [ "$size" -ge 29000000 ]; then
  echo "OK: الحجم ≥ 29MB (المتوقع 29704738)"
else
  echo 'KARA-LIVE-FAIL: الحجم أصغر من المتوقع أو الرابط ميت'; exit 1
fi
# الحد الأدنى في الكود لازم يكون تحت الحجم الحقيقي (نفس درس OCR v1591)
minb=$(grep -o '29_000_000L' "$SRC/ToolBox.kt" | head -1)
[ -n "$minb" ] && echo 'OK: minBytes = 29_000_000 أقل من الحجم الحقيقي'
echo 'KARA-TEST-OK'
