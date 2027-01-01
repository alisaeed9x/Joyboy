# Joyboy v2140 — «من الأول» وتغيير الإعدادات أثناء التشغيل في Lite + أزرار النسخ (فوق v2139)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد (مشغّل Lite)
- «ابدأ» بيسألك: كمّل ولا من الأول. القديم بيتحفظ نسخة قبل الإعادة.
- لو غيّرت المحرك وهي شغّالة بيظهر «طبّق».
- تغيير اللهجة أو «تفريغ بس» بيسري على الشغّال.
- «📋 نسخ كل الترجمات» في قايمة الجمل، و«📋 نسخ اللوج» في اللوج.

## 🐞 اتصلح
- اللوج رجع بشكل Lite.

## 🛠️ البيلد
- v2139 ما طلعتش بسبب خطأ في شيت الترجمة، واتصلح هنا.

## ⚠️ خد بالك
- ترجمة الشاشة (البصري) وفصلها عن ترجمة الصوت لسه مش موجودين في Lite.

<details><summary>التفاصيل التقنية</summary>

`BgJob.fresh` · `LiteHost` (snapshot/liveApply/stopAndWait) · `NvLiteActivity.posNow` · `PlyNvTr.copy/log`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   AI_GUIDE.md
➕ أضاف:  CHANGES_v2140.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BgTranslate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/NvLiteActivity.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2139-run582` (للرجوع: Actions ← Rollback)
