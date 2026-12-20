# Joyboy v2107 — استرجاع الجلسة من «المتصفح» + نظافة مركز الموديلات (فوق v2106)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- دوسة الميني بلاير: صفحة الفيديو كانت بتتلف لاندسكيب (شاشة كاملة) لو الفيديو عريض. دلوقتي بتفتح بورتريه على صفحة الفيديو (تحميل / صوت بس / مشاركة…). تخمين من الكود — جرّبها.

## ✨ جديد
- **استرجاع آخر جلسة قبل الأحمر:** دوسة مطوّلة 5 ثواني على زرار «المتصفح» في الشريط السفلي ← اهتزاز ← بصمة أو قفل الشاشة ← استرجاع. شغّال بس لو الميزة مفعّلة وفيه نسخة محفوظة، وغير كده مفيش رد فعل.
- **لغات الترجمة الأوفلاين (ML Kit):** 59 لغة. اللي ظاهر عربي وإنجليزي وياباني واللي نزّلته، والباقي بمربع بحث في مركز الموديلات.

## 🗑️ اتشال
- موديل «Whisper-small لهجات عربية» من مركز الموديلات وخيار الاختيار بينه وبين Drone (Drone فضل). الملفات المنزّلة قبل كده فاضلة على الجهاز.
- الـ5 دوسات السريعة على زرار الميديا (اتبدلت بدوسة المتصفح).

## ⚠️ خد بالك
- شريط التقدّم في صفحة الفيديو لسه ما اتعملش.

<details><summary>التفاصيل التقنية</summary>
VaultHold.kt (جديد) + BottomNav.kt (خلية idx==2 dispatchTouchEvent) · clint MainActivity.openCapture · حذف VaultDelegate.kt · EngArasr.kt · MlKitTr.kt (LANGS/TOP) · ModelCenterUi.kt (mlkitGroup) · Player.kt (wantLand: ytpage → null) · AI_GUIDE.md · kt_manifest.txt.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   AI_GUIDE.md
➕ أضاف:  CHANGES_v2107.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngArasr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MlKitTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/VaultHold.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/browser/delegates/VaultDelegate.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2106-run548` (للرجوع: Actions ← Rollback)
