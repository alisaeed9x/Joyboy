# Joyboy v2239 — دبلجة سريعة أو دقيقة (فوق v2238)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- آخر نسختين ما نزلوش خالص → المفروض النسخة دي تنزل عادي، ومعاها الترجمة الدقيقة.

## ✨ جديد
- في تبويب «دبلجة» (وفي إعدادات الدبلجة ← عام): «⚡ دبلجة سريعة» أو «🎯 دبلجة دقيقة». الدقيقة بتشغّل المراجعة من نفسها.
- لو الفيديو مترجم قبل كده واخترت الدقيقة، التطبيق بيسألك تترجم من الأول ولا لأ.

## ⚠️ خد بالك
- الافتراضي «سريعة».
- الدقيقة مع جيميناي بس، ومحتاجة مفتاحين على الأقل.

<details><summary>التفاصيل التقنية</summary>
DubSet (dub_acc) · GemPlug.precise · TrLaneUi · DubUi · Player.dubToggle.
البيلد كان واقع في بوابة فصل المحركات: GemPrecise.kt → EngGemPrecise.kt، وقدرة EnginePlug.accurateDub بدل GemPlug.id.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2239.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
↔ نقل:    app/src/main/java/com/tttt/subtitler/GemPrecise.kt	app/src/main/java/com/tttt/subtitler/EngGemPrecise.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2238-run682` (للرجوع: Actions ← Rollback)
