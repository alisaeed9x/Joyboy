#!/usr/bin/env bash
# (v1938) بوابة «استخراج الصوت والقص» — الميزتين اتشالوا في v1936 بقرار علي.
# كانت (v1606/v1607) بتتأكد إن المسار موجود؛ دلوقتي بتتأكد العكس: إن الكود ماجاش تاني.
set -uo pipefail
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
fail=0
for pat in 'fun extractAudioPublic' 'fun trimPublic' 'private fun trimFile' 'fun extractAudio(v: VideoItem)' 'fun trim(v: VideoItem)' 'onExtractAudio' 'lib.onTrim' '🎧 استخراج الصوت (M4A)' '✂ قص مقطع من الفيديو'; do
  if grep -rqF -- "$pat" "$SRC"; then echo "رجع كود اتشال: $pat"; fail=1; else echo "OK: مفيش $pat"; fi
done
[ "$fail" -ne 0 ] && { echo 'AX-STATIC-FAIL'; exit 1; }
echo 'AUDIO-EXTRACT-REMOVED-OK'
