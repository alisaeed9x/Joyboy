# Joyboy v2044 — شاشة اللودنج القديمة رجعت (صغيّرة) (فوق v2043)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- صورة Joyboy القديمة (الروبوت بالطاقية) رجعت كشاشة لودنج، وحجمها بقى حوالي 25 كيلوبايت بدل 250.
- بتظهر من أول لحظة أول ما تدخل البرنامج، فمفيش لون بني ولا شاشة سودا ظاهرة.
- بتفضل لحد ما فيديوهات الميديا تظهر، وبعدها تتشال بنعومة. حد أقصى 5 ثواني.
- علامة التحميل اللي كانت بتبان في الأول بقت متغطية تحتها.

## ⚠️ خد بالك
- على أندرويد 12 وفوق النظام بيعرض لحظة قصيرة جدًا لون بني سادة قبل الصورة، ده من النظام نفسه.
- نتشة التحميلات (0.8 ثانية) ونتشة تصغير الفيديو (ثانية) ما اتصلحوش لسه، محتاجين لوج من النسخة دي.

<details><summary>التفاصيل التقنية</summary>

- `Prewarm.splash`: بقت صورة `splash_joy_small.webp` (540×1200) مكان النص، وبتتقفل لما `LibraryUi.firstShown` يبقى true (أول نتيجة: فيديوهات أو قايمة فاضية أو صلاحية) بعد 700ms على الأقل وحد أقصى 5000ms.
- ثيم جديد `AppMainLaunch` لـMainActivity بس، خلفيته `splash_window_main.xml`. بعد قفل الشاشة بتتبدّل خلفية النافذة للون الثيم.
- `Main.kt`: لو مفيش شاشة لودنج (فتح من تبويب أو إعادة إنشاء) خلفية النافذة بتبقى سادة على طول.
- `LibraryUi.kt`: متغيّر `firstShown`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2044.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/AndroidManifest.xml
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Prewarm.kt
➕ أضاف:  app/src/main/res/drawable-nodpi/splash_joy_small.webp
➕ أضاف:  app/src/main/res/drawable/splash_window_main.xml
✏️ عدّل:   app/src/main/res/values-v31/themes_splash.xml
✏️ عدّل:   app/src/main/res/values/themes_splash.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2043-run486` (للرجوع: Actions ← Rollback)
