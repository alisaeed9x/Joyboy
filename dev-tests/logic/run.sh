#!/bin/bash
# تجهيز المحاكي (ميديا + أذونات + لغة) وبعدين الزحف
adb wait-for-device; adb shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 2; done'; sleep 5
adb root; sleep 3; adb wait-for-device
adb shell settings put global hide_error_dialogs 1
for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 0; done   # من غيرها قراية الشاشة بتاخد دقيقة
adb install -r -g app.apk || exit 1
adb shell appops set com.tttt.joyboy MANAGE_EXTERNAL_STORAGE allow
adb shell mkdir -p /sdcard/Movies /sdcard/Music
for n in a b c; do
  ffmpeg -v error -y -f lavfi -i testsrc=size=640x360:rate=24:duration=90 -f lavfi -i sine=frequency=440:duration=90 -c:v libx264 -pix_fmt yuv420p -c:a aac -shortest jb_$n.mp4
  ffmpeg -v error -y -f lavfi -i sine=frequency=330:duration=60 -c:a libmp3lame -metadata title=song_$n song_$n.mp3
  adb push jb_$n.mp4 /sdcard/Movies/; adb push song_$n.mp3 /sdcard/Music/
done
# فهرسة الميديا (برودكاست SCAN_FILE القديم مابقاش شغال على أندرويد 14)
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null
sleep 5
adb shell content query --uri content://media/external/video/media --projection _id:_display_name
adb shell am start -n com.tttt.joyboy/com.tttt.subtitler.MainActivity; sleep 8; adb shell am force-stop com.tttt.joyboy
# أول تشغيل: نقفل «الإعداد الأول» و«الجديد في النسخة» ونمنح الأذونات الخاصة
P=com.tttt.joyboy
for op in SYSTEM_ALERT_WINDOW WRITE_SETTINGS GET_USAGE_STATS REQUEST_INSTALL_PACKAGES; do adb shell appops set $P $op allow; done
adb shell dumpsys deviceidle whitelist +$P >/dev/null
adb shell cmd notification allow_listener $P/com.tttt.subtitler.SongNotifListener
VER=$(adb shell dumpsys package $P | grep -m1 versionName | cut -d= -f2 | tr -d '\r')
printf '{"prefs":{"key_later":"1","wn_seen":"%s"}}' "$VER" > /tmp/prefs.json
EMUREQ=/tmp/prefs.json python3 dev-tests/inject_keys.py
adb shell 'chown $(stat -c %u:%g /data/data/com.tttt.joyboy) /data/data/com.tttt.joyboy/shared_prefs/p.xml; restorecon /data/data/com.tttt.joyboy/shared_prefs/p.xml'
# بوابة: لازم الشاشة الرئيسية تظهر من غير شيتات قبل ما نبدأ، وإلا الرن مالوش قيمة
if [ "$MODE" != tv ]; then
  adb shell am start -n $P/com.tttt.subtitler.MainActivity; sleep 25
  for i in 1 2 3 4; do
    adb exec-out uiautomator dump /dev/tty > /tmp/ui.xml 2>/dev/null
    grep -q "isn't responding" /tmp/ui.xml && { adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null; sleep 5; continue; }
    break
  done
  if ! grep -q "المزيد" /tmp/ui.xml || grep -qE "الإعداد الأول|isn.t responding" /tmp/ui.xml; then
    mkdir -p out; adb exec-out screencap -p > /tmp/gate.png; python3 -c "from PIL import Image;i=Image.open('/tmp/gate.png').convert('RGB');i.thumbnail((500,900));i.save('out/gate.jpg')"
    echo "GATE FAIL | البرنامج ما وصلش للشاشة الرئيسية — وقفنا" > out/report.txt; bash dev-tests/logic/push.sh; exit 1
  fi
  adb shell am force-stop $P
fi
${RUN_CMD:-python3 dev-tests/logic/crawl.py}
