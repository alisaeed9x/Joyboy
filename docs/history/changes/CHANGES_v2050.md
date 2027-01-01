# Joyboy v2050 — حجم أصغر: الخطوط الإضافية بتتنزّل في الخلفية (فوق v2049)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- البرنامج أصغر بحوالي ٢ ميجا: خط الترجمة الأساسي وخط الواجهة بس جوه البرنامج.
- باقي الخطوط (٢٠ خط) بتنزل لوحدها في الخلفية بعد فتح البرنامج، مرة واحدة.

## ⚠️ خد بالك
- أول فتح من غير نت: الخط المختار (لو مش الأساسي) هيظهر بخط الجهاز لحد ما ينزل.

<details><summary>التفاصيل التقنية</summary>

- `FontStore` في `BigAssets.kt` (بصمة SHA-256، رابط مثبّت على كوميت)، و`SubtitleView`/`MusicUi` بيحمّلوا منه.
- الخطوط اتضافت لـ`ignoreAssetsPattern`؛ الملفات لسه في الريبو.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2050.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BigAssets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubtitleView.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2049-run490` (للرجوع: Actions ← Rollback)
