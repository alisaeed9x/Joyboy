# Joyboy v2182 — سجل الجمل والدبلجة جوه لوج المشغل (فوق v2181)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- في المشغل: 📜 اللوج ← «🗣 الجمل والدبلجة»: كل جملة ظهرت امتى واختفت امتى، بالأصل والترجمة.
- الجملة المدبلجة: بدأت وخلصت امتى، صوتها قد إيه، وقتها المفروض قد إيه، بأنهي محرك، والنص المنطوق بالتشكيل.
- بيعلّم: ما ظهرتش، ما اتقالتش (والسبب)، متأخرة، أطول من وقتها، اتقطعت. وفوق ملخص بالأعداد.
- «📋 نسخ اللي ظاهر» بينسخ السجل، وهو كمان بيتحفظ مع لوج الفيديو.
- في المشغل الجديد بيظهر أول «📜 اللوج» (للترجمة بس).

## ⚠️ خد بالك
- التشكيل بيظهر في «المنطوق بالتشكيل» للجمل المدبلجة؛ الترجمة المكتوبة بتتسجل زي ما ظهرت.
- الأوقات بتوقيت الفيديو، بدقة حوالي ربع ثانية.
- الزرار الأحمر بيمسح السجل.

<details><summary>التفاصيل التقنية</summary>
SentenceTrace (جديد)، SubtitleView.onShown، Player، PlyNvTr، Dubber، LogArchive.MAX_LOG، JoyApp.onPanic.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2182.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchive.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/SentenceTrace.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubtitleView.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2181-run624` (للرجوع: Actions ← Rollback)
