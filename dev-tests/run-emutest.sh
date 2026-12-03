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
python3 dev-tests/emutest.py
EMU_RC=$?
adb logcat -d > emu-out/logcat.txt 2>&1 || true
# مقارنة الترجمة بالمرجع (لو فيه ملفات تقدم اتسحبت)
python3 dev-tests/srt_compare.py emu-out/progress || true
# تطهير أي قيم مفاتيح من كل ملفات emu-out قبل رفعها كـartifact على ريبو public
python3 dev-tests/sanitize_out.py emu-out || true
# أخضر بجد بس: أي assertion فاشلة في السويت = الرن أحمر (الـartifacts بتترفع قبل كده بـif:always)
exit $EMU_RC
