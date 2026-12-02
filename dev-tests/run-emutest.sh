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
adb install -r app.apk
# أذونات أساسية من غير دايالوج (عشان الأوتوميشن ميعلقش) — الباقي بيتعامل معاه emutest كبوب أب
adb shell pm grant com.tttt.joyboy android.permission.POST_NOTIFICATIONS || true
adb shell pm grant com.tttt.joyboy android.permission.RECORD_AUDIO || true
# حقن مفاتيح المحركات قبل أول تشغيلة خالص (لو السيكريتس موجودة) — القيم مش بتتكتب في اللوج
if [ -n "$GEMINI_KEYS" ] || [ -n "$GEMINI_KEY" ] || [ -n "$GROQ_KEYS" ] || [ -n "$GROQ_KEY" ]; then
  adb shell mkdir -p /data/data/com.tttt.joyboy/shared_prefs || true
  python3 dev-tests/inject_keys.py || true
fi
python3 dev-tests/emutest.py
adb logcat -d > emu-out/logcat.txt 2>&1 || true
# مقارنة الترجمة بالمرجع (لو فيه ملفات تقدم اتسحبت)
python3 dev-tests/srt_compare.py emu-out/progress || true
