# Joyboy v2212 — قايمة الأغاني بقت بتفضل، وأفعال أكتر ومشاركة متعددة (فوق v2211)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لو النت قطع أثناء البحث عن الكلمات كانت بتتحفظ «ما لقيتش» → بقت بتتجرّب تاني.
- مسح قايمة تشغيل كان من غير سؤال → بقى بيسأل الأول.
- إضافة أغاني لقايمة كانت بتعرض أول 300 بس → بقت كلها.

## ✨ جديد
- اقفل التطبيق وافتحه وادخل الموسيقى: نفس القايمة ونفس المكان، ومش بتشتغل غير لما تدوس تشغيل.
- في «التالي في القايمة»: ضغطة مطوّلة على أغنية ← لفوق، لتحت، بعد الحالية، أو شيلها.
- في ⋮ من شاشة الأغنية: ضيف لقايمة تشغيل، مشاركة، حذف من الجهاز.
- مشاركة كذا حاجة مع بعض: تنزيلات المتصفح (حدّد ← المزيد ← مشاركة)، والمصطادة (حدّد ← ⋮ ← مشاركة الروابط).

## ⚠️ خد بالك
- الزرار الأحمر بقى بيوقّف الموسيقى ويمسح القايمة المحفوظة (ممكن يكون فيها صوت فيديو).

<details><summary>التفاصيل التقنية</summary>
MusicEngine: saveQueue, restoreQueue, wipeQueue, editQueue. MusicUi: queueItemMenu, addToPlaylist, confirmDo, plPickTracks, moreSheet. Lyrics.fetch. DownloadsActivity.shareFiles, DownloadsSelectionSheet, LibraryUi.selMenu.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2212.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Lyrics.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadItemSheet.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsScreen.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2211-run655` (للرجوع: Actions ← Rollback)
