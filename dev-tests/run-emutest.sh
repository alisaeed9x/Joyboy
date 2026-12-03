#!/bin/bash
# (v15.79) تشغيل اختبارات المحاكي: تثبيت + حقن مفاتيح (لو موجودة) + سويت الاختبارات + جمع النتايج
set -x
mkdir -p emu-out
adb wait-for-device
adb shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 2; done'
sleep 5
adb root || true
sleep 3
adb wait-for-device || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global anr_show_background 0 || true
adb install -r app.apk
# منح كل أذونات التشغيل اللي في المانيفست مقدمًا (عشان دايالوجات الأذونات متغطيش الاختبار)
AAPT=$(ls "$ANDROID_HOME"/build-tools/*/aapt 2>/dev/null | sort -V | tail -1)
if [ -n "$AAPT" ]; then
  for p in $("$AAPT" dump permissions app.apk | sed -n "s/.*name='\([^']*\)'.*/\1/p" | grep '^android\.permission\.' | sort -u); do
    adb shell pm grant com.tttt.joyboy "$p" 2>/dev/null || true
  done
else
  adb shell pm grant com.tttt.joyboy android.permission.POST_NOTIFICATIONS || true
  adb shell pm grant com.tttt.joyboy android.permission.RECORD_AUDIO || true
  adb shell pm grant com.tttt.joyboy android.permission.READ_MEDIA_AUDIO || true
  adb shell pm grant com.tttt.joyboy android.permission.READ_MEDIA_VIDEO || true
fi
# حقن الإعدادات (لغة عربي ثابتة + المحرك) والمفاتيح قبل أول تشغيلة خالص — القيم مش بتتكتب في اللوج
adb shell mkdir -p /data/data/com.tttt.joyboy/shared_prefs || true
python3 dev-tests/inject_keys.py || true

# بث تقدّم لايف كل 3 دقايق: سحب checklog من الجهاز + تعقيم + كوميت testlog/progress-<engine>.md (ملف مستقل لكل رن متوازي)
ENG_LABEL=$(python3 -c "import json,os;req=json.load(open(os.environ.get('EMUREQ','dev-tests/test-request.json')));print(req.get('engine') or req.get('suite') or 'A')" 2>/dev/null || echo A)
git config user.name "joyboy-bot"; git config user.email "bot@users.noreply.github.com"
(
  sleep 100
  while true; do
    TS=$(date -u +%H:%M:%S)
    adb root >/dev/null 2>&1 || true
    rm -rf /tmp/prog-cl && mkdir -p /tmp/prog-cl
    adb pull /data/data/com.tttt.joyboy/files/checklog/ /tmp/prog-cl/ >/dev/null 2>&1 || true
    mkdir -p emu-out/progress-live
    { echo "# progress $ENG_LABEL — $TS UTC"; echo '```'; find /tmp/prog-cl/checklog -type f -exec cat {} + 2>/dev/null | tail -60; echo '```'; } > emu-out/progress-live/progress.md
    python3 dev-tests/sanitize_out.py emu-out/progress-live >/dev/null 2>&1 || true
    mkdir -p testlog
    cp emu-out/progress-live/progress.md "testlog/progress-$ENG_LABEL.md" 2>/dev/null || true
    git add "testlog/progress-$ENG_LABEL.md" >/dev/null 2>&1 || true
    git commit -m "progress: $ENG_LABEL $TS" >/dev/null 2>&1 || true
    for i in 1 2 3; do git push >/dev/null 2>&1 && break; git pull --rebase >/dev/null 2>&1 || true; done
    sleep 180
  done
) &
PROG_PID=$!
python3 dev-tests/emutest.py
EMU_RC=$?
kill $PROG_PID 2>/dev/null || true
adb logcat -d > emu-out/logcat.txt 2>&1 || true
# مراجع بديلة من ملف الطلب (ref_ja_url/ref_ar_url — VTT أو SRT) بتتنزّل وتتحوّل قبل المقارنة
python3 dev-tests/ref_fetch.py "$EMUREQ" || true
# مقارنة الترجمة بالمرجع (لو فيه ملفات تقدم اتسحبت)
python3 dev-tests/srt_compare.py emu-out/progress || true
# (v1589) فحص الصوت المرفوع الفعلي round-trip: مدة الـm4a ≈ طول الباتش ومستواه مش صمت — بيفصل «الترميز عندنا بايظ» عن «جروك بيفكّه غلط» (أدلة run 47101702921: كل باتش ٦٠ث ← «you» واحدة = ويسبر بيتغذّى صمت)
for af in emu-out/last_chunk.m4a emu-out/last_chunk.wav; do
  if [ -f "$af" ]; then
    echo "== round-trip: $af =="
    ffprobe -v error -show_entries format=duration,size,bit_rate -of default=noprint_wrappers=1 "$af" || true
    ffmpeg -hide_banner -i "$af" -af astats=metadata=1 -f null - 2>&1 | grep -iE "RMS level dB|Peak level dB" | head -4 || true
  fi
done
# تطهير أي قيم مفاتيح من كل ملفات emu-out قبل رفعها كـartifact على ريبو public
python3 dev-tests/sanitize_out.py emu-out || true
# أخضر بجد بس: أي assertion فاشلة في السويت = الرن أحمر (الـartifacts بتترفع قبل كده بـif:always)
exit $EMU_RC
