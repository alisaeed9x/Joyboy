#!/usr/bin/env bash
# (v1606) بوابة «استخراج الصوت» لفيديوهات المكتبة — ثابتة ومانعة.
# بتأكد إن المسار كامل: قايمة الفيديو → MediaOps → غلاف Downloader العام → finishAudio/publish (M4A في التنزيلات).
set -uo pipefail
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
fail=0
for pat in 'fun extractAudioPublic' 'finishAudio(ctx, raw, safeName(base), tmpDir)' 'openInputStream(android.net.Uri.parse(src))'; do
  if grep -q "$pat" "$SRC/Downloader.kt"; then echo "OK: Downloader فيه $pat"; else echo "MISSING في Downloader: $pat"; fail=1; fi
done
for pat in 'fun extractAudio(v: VideoItem)' 'Downloader.extractAudioPublic'; do
  if grep -q "$pat" "$SRC/MediaOps.kt"; then echo "OK: MediaOps فيه $pat"; else echo "MISSING في MediaOps: $pat"; fail=1; fi
done
if grep -q '🎧 استخراج الصوت (M4A)' "$SRC/LibraryUi.kt" && grep -q 'onExtractAudio' "$SRC/LibraryUi.kt"; then echo 'OK: عنصر القايمة والكولباك'; else echo 'MISSING: عنصر القايمة في LibraryUi'; fail=1; fi
if grep -q 'lib.onExtractAudio = ' "$SRC/Main.kt"; then echo 'OK: الربط في Main'; else echo 'MISSING: ربط Main'; fail=1; fi
# الاستخراج لازم يستخدم MediaMuxer (من غير مكتبات جديدة — قاعدة الريبو)
if grep -q 'MediaMuxer(out.absolutePath' "$SRC/Downloader.kt"; then echo 'OK: MediaMuxer من غير اعتماديات'; else echo 'MISSING: MediaMuxer'; fail=1; fi
# (v1607) قص الفيديو: نفس البوابة — trimPublic/trimFile + عنصر القايمة والربط
for pat in 'fun trimPublic' 'private fun trimFile' 'SEEK_TO_PREVIOUS_SYNC'; do
  if grep -q "$pat" "$SRC/Downloader.kt"; then echo "OK: Downloader فيه $pat"; else echo "MISSING في Downloader: $pat"; fail=1; fi
done
if grep -q 'fun trim(v: VideoItem)' "$SRC/MediaOps.kt" && grep -q 'Downloader.trimPublic' "$SRC/MediaOps.kt"; then echo 'OK: MediaOps.trim'; else echo 'MISSING: MediaOps.trim'; fail=1; fi
if grep -q '✂ قص مقطع من الفيديو' "$SRC/LibraryUi.kt" && grep -q 'lib.onTrim = ' "$SRC/Main.kt"; then echo 'OK: قايمة القص والربط'; else echo 'MISSING: قايمة القص'; fail=1; fi
[ "$fail" -ne 0 ] && { echo 'AX-STATIC-FAIL'; exit 1; }
echo 'AUDIO-EXTRACT-OK'
