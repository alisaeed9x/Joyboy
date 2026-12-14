# Joyboy v1943 — تشغيل المتصفح في مشغّل Joyboy · صوت وصورة يوتيوب ملف واحد (فوق v1942)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- لما المتصفح يلقط فيديو ودوست تشغيل، بيتفتح في **مشغّل Joyboy** بدل مشغّل المتصفح أو Lucky (بنفس الكوكيز والمصدر).
- في قايمة الفيديوهات الملقوطة (فيديو 1 · 2 · 3 …) كل فيديو ليه دلوقتي: **تشغيل في Joyboy** و**ترجمة في Joyboy** و**تحميل**.
- اللينكات والملفات المتحمّلة اللي كانت بتتفتح في مشغّل المتصفح أو Lucky بقت بتتفتح في مشغّل Joyboy.

## 🐞 اتصلح
- تحميل فيديو من يوتيوب (وأي فيديو صوته منفصل) كان بينزل ملفين: صورة من غير صوت وصوت لوحده. دلوقتي بيتدمجوا في **ملف واحد بالصوت** والملف الزيادة بيتشال.

## ⚠️ خد بالك
- لو مفيش لينك فيديو اتلقط في الصفحة (فيديو محمي أو blob) المتصفح بيكمّل بمشغّله زي الأول لحد ما نلاقي طريقة تانية.
- لو الدمج فشل لسبب في صيغة الملف، الملفين بيفضلوا زي ما كانوا (مفيش ضياع).
- صفحات يوتيوب جوه المتصفح لسه بتتشغّل بمشغّل المتصفح؛ التشغيل في Joyboy ليها من زرار يوتيوب في التطبيق.

<details><summary>التفاصيل التقنية</summary>

- `JoyHost`: `playStream` / `playMedia` / `playFile` بيفتحوا `PlayerActivity` بـextras (`url` `ref` `ua` `cookie` `page` `aurl` `hls` `autotr`) — نفس مسار `playWeb`.
- `MediaCaptureDialog` + `MediaCaptureRow`: `onPlayJoy` بدل Lucky/VideoPreview + بند «ترجمة في Joyboy».
- `MainVideoDelegate`: `enterVideoTakeover` يحوّل لـJoyboy لو في ميديا ملقوطة؛ `handOffToNativePlayer` كمان.
- `MainLinkDelegate` · `MainDownloadDialogDelegate` · `DownloadsActivity` · `GrabberActivity` ← JoyHost.
- `JoyDl.mergeAv`: `MediaRemuxer.remuxSegments` للفيديو + الصوت ثم `verify` ثم استبدال ملف الصورة وحذف عنصر الصوت من Clint.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1943.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyDl.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainDownloadDialogDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainLinkDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainMediaCaptureDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainVideoDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/grabber/GrabberActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureRow.kt
✏️ عدّل:   clint/src/main/res/values-ar/strings.xml
✏️ عدّل:   clint/src/main/res/values/strings.xml
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1942-run453` (للرجوع: Actions ← Rollback)
