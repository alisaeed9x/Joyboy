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
# أول تشغيلة عشان ملفات البرنامج تتعمل
adb shell monkey -p com.tttt.subtitler -c android.intent.category.LAUNCHER 1 || true
sleep 10
# حقن مفاتيح المحركات في الإعدادات (لو السيكريتس موجودة) — القيم مش بتتكتب في اللوج
if [ -n "$GEMINI_KEY" ] || [ -n "$GROQ_KEY" ]; then
  python3 dev-tests/inject_keys.py || true
  adb shell am force-stop com.tttt.subtitler || true
  sleep 2
  adb shell monkey -p com.tttt.subtitler -c android.intent.category.LAUNCHER 1 || true
  sleep 8
fi
python3 dev-tests/emutest.py
adb logcat -d > emu-out/logcat.txt 2>&1 || true
