# Joyboy v2135 — إعادة تشغيل مضمونة بعد الاسترجاع + تعديلات مشغّل Lite

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **التطبيق كان بيقفل بعد أول استرجاع جلسة:** كان بيفتح نفسه ويقتل نفسه في نفس اللحظة فبيقفل ومايرجعش. دلوقتي بيتعاد تشغيله بشكل مضمون (عملية وسيطة بتقفله وتفتحه من الأول).
- **إعدادات شكل الترجمة في مشغّل Lite ماكانتش بتتطبّق على ترجمة المحرك:** الحجم واللون والخلفية والخط والعريض ومكان الترجمة بقوا بيتطبّقوا عليها.

## ✨ مشغّل Lite
- أزرار التشغيل (السابق · رجوع · تشغيل · قدّام · التالي) بقت **تحت شريط التقدّم**.
- زرار الاستريتش والتدوير بقوا **يمين**، وفي اليسار القفل وPiP.
- شريط التقدّم الافتراضي بقى أسمك وأحلى.
- المشغّل بقى **بيتبع ثيم التطبيق** (فاتح/داكن واللون الأساسي والخلفيات).
- لو كنت غيّرت مكان الأزرار أو شكل الشريط بنفسك قبل كده، اختيارك هو اللي هيفضل.

## ⚠️ ما اتعملش
- شكل أزرار الترجمة وقوايمها (إعداد · جمل · لوج) ما بقاش زي مشغّل الأساسي: قايمة إعدادات الترجمة هناك جوه كود المشغّل الأساسي نفسه، وعشان تتشارك محتاجة تتفصل الأول. باتش لوحده.
- **المتصفح:** أخطاء `Brotli stream decoding failed` في يوتيوب ظاهرة في اللوج، ما اتلمستش.

<details><summary>التفاصيل التقنية</summary>

- `RestartAct` (`:restart`، manifest) + `PanicVault.restoreAndRestart`: بيشغّل `RestartAct` بـ`next`/`pid`؛ الأخير بيقتل الرئيسية ويفتح الـlauncher. احتياطي: الطريقة القديمة.
- `NvTrLayer`: بارامترات `textSizeScale/bgStyle/font/bold/textColor/verticalOffsetFraction` من `VideoScreen`.
- `PlaybackSettingsRepository`: `isBottomLayoutEnabled=true`، `bottomLeft=ASPECT_RATIO,SCREEN_ROTATION`، `bottomRight=LOCK_CONTROLS,PICTURE_IN_PICTURE`، `seekBarStyle=THICK`. الإعدادات المحفوظة بتغلب.
- `NvAppTheme.provider` (يسجّله `NvLiteBridge.install`) ← `NosvedPlayerTheme` بيطبّق primary/background/surface/text على `ColorScheme`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   CHANGES_v2133.md
✏️ عدّل:   CHANGES_v2134.md
➕ أضاف:  CHANGES_v2135.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/AndroidManifest.xml
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PanicVault.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvPlug.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/RestartAct.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/NvAppTheme.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/NvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/repository/PlaybackSettingsRepository.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/VideoScreen.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/theme/Theme.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2134-run577` (للرجوع: Actions ← Rollback)
