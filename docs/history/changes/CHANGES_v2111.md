# Joyboy v2111 — لودنج «الميديا» في المتصفح + الفيديو الكبير الأول + التكبير من الصورة الصغيرة من غير لودنج (فوق v2110)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- شاشة «الميديا» في المتصفح كانت بتقول «مفيش وسائط» وانت لسه في أول ثواني الفحص، من غير أي علامة تحميل. دلوقتي أول ٨ ثواني بيظهر لودنج وشريط تقدّم، ولو ما لقطش حاجة بعدها تظهر رسالة «مفيش وسائط» بجد.
- الفيديوهات القصيرة (الإعلانات) كانت بتظهر الأول لأنها بتتلقط قبل الفيلم. دلوقتي الفيديو الكبير بيظهر الأول والصغير آخر القايمة. (طريقة اللقط نفسها ما اتغيّرتش، والترتيب اليدوي بالحجم/الأحدث/الأقدم زي ما هو.)
- لما تدوس على الصورة الصغيرة عشان ترجع لصفحة الفيديو، كان بيظهر لودنج صغير كأنه بيفتح الفيديو من الأول. دلوقتي الفيديو بيرجع من غير لودنج، وبعد ثانية ونص لو لسه بيحمّل فعلًا هيظهر اللودنج العادي.

## ⚠️ خد بالك
- لو اللودنج الصغير لسه بيظهر عند الرجوع من الصورة الصغيرة، ابعتلي وقت الفيديو والجودة المختارة في الإعدادات.
- الإعلانات القصيرة اللي حجمها مجهول لسه ممكن تظهر في الآخر (مش بتتشال)؛ الشيل بيتم من فلتر الحجم الموجود.

<details><summary>التفاصيل التقنية</summary>

- `MediaCaptureDialog.kt`: `scanElapsed` (٨ث) + `LinearProgressIndicator` + `MediaCaptureScanningState`؛ ترتيب الكروت في وضع QUALITY بـ`cardWeight` ثم `cardDuration`.
- `MediaVideoCards.kt`: `cardWeight` / `cardDuration`.
- `MediaCapturePanels.kt`: `MediaCaptureScanningState`.
- `Player.kt`: `handoffQuietUntil` (١٫٥ث) بعد `YtHandoff.take()`؛ `setBuffering` و`ytBusy(true)` بيتجاهلوا الطلب في الفترة دي، و`setBuffering` بيعيد الفحص بعد ١٫٦ث.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2111.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCapturePanels.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaVideoCards.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2110-run552` (للرجوع: Actions ← Rollback)
