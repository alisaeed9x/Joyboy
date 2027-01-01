# Joyboy v2058 — تخفيف حجم البرنامج (فوق v2057)

> **ما اتعملش compile ولا اتجرّب على جهاز.** التوفير اللي تحت تقديرات من قياس آخر APK (17.1 ميجا).

## ✨ جديد
- **صور أصغر:** صور الأيقونات والصورة الافتراضية للفيديو (`no_poster`) والمسكوت اتضغطت أكتر. الفرق في الشكل صعب تلاحظه. توفير حوالي **0.6 ميجا**.
- **كود أصغر (تغيير الأسماء في R8):** أسماء الكلاسات والدوال في كود التطبيق والمتصفح بقت قصيرة، وده بيصغّر ملف الكود. توفير متوقع حوالي **1 ميجا أو أكتر**. المكتبات الخارجية (يوتيوب، ML Kit، وغيرها) فضلت بأسماءها عشان ما تتكسرش.

## ⚠️ خد بالك
- لو حاجة وقعت أو اتصرفت غلط بعد التحديث (خصوصًا في المتصفح أو يوتيوب أو الترجمة الأوفلاين)، قولي أرجّع تغيير الأسماء بسطر واحد: `joyObf=false` في `gradle.properties`.
- بعد التغيير، رسايل الأخطاء الفنية في اللوج ممكن تظهر بأسماء قصيرة غريبة (زي `a.b.c`). ده طبيعي ومش عيب في البرنامج.
- التبويبات والتحميلات المجدولة اللي كانت مستنية قبل التحديث ممكن ما تكملش مرة واحدة بس، وبعدها بتشتغل عادي.

<details><summary>التفاصيل التقنية</summary>

- `proguard-rules.pro`: اتشال `-dontobfuscate`، واتضاف `-keepnames class !com.tttt.subtitler.**, !com.jhaiian.clint.**, ** { *; }` (الأسماء بتتغيّر لكود التطبيق بس) + `-keepattributes SourceFile,LineNumberTable`.
- `clint/proguard-rules.pro`: `-keep` ← `-keep,allowobfuscation` لـ`com.jhaiian.clint.**`.
- `build.gradle.kts`: خاصية `joyObf` (الافتراضي true). لو false بيضيف `proguard-noobf.pro` (`-dontobfuscate`).
- الصور: 7 صور WebP في `drawable-nodpi` اتعمل لها re-encode بجودة 92 مع الشفافية، و`mc_empty` و`mc_mascot` اتحوّلوا من PNG لـWebP lossless (الـPNG القديم بيتمسح لوحده في `pruneDupRes`).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2058.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
➕ أضاف:  app/proguard-noobf.pro
➕ أضاف:  app/proguard-obf.pro
✏️ عدّل:   app/proguard-rules.pro
✏️ عدّل:   app/src/main/res/drawable-nodpi/ic_joy_browser_bg.webp
✏️ عدّل:   app/src/main/res/drawable-nodpi/ic_joy_browser_fg.webp
✏️ عدّل:   app/src/main/res/drawable-nodpi/ic_joy_main_bg.webp
✏️ عدّل:   app/src/main/res/drawable-nodpi/ic_joy_main_fg.webp
✏️ عدّل:   app/src/main/res/drawable-nodpi/ic_joy_yt_bg.webp
✏️ عدّل:   app/src/main/res/drawable-nodpi/ic_joy_yt_fg.webp
➕ أضاف:  app/src/main/res/drawable-nodpi/mc_empty.webp
➕ أضاف:  app/src/main/res/drawable-nodpi/mc_mascot.webp
✏️ عدّل:   app/src/main/res/drawable-nodpi/no_poster.webp
✏️ عدّل:   clint/proguard-rules.pro
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2057-run498` (للرجوع: Actions ← Rollback)
