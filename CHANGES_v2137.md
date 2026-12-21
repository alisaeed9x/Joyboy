# Joyboy v2137 — شيت الترجمة والنقط الخضرا بقوا مشتركين بين المشغّلين (فوق v2136)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- **مشغّل Lite:** دوسة «ترجم» أو ⚙ بتفتح نفس شيت الترجمة بتاع المشغّل الأساسي وقوايمه (المحرك · الموديل · اللهجة · مترجم التفريغ · الأدوات).
- **الجمل الخضرا تحت شريط التقدّم** بقت في Lite بنفس رسم الأساسي.

## ⚠️ خد بالك
- Lite فيه مسار الصوت بس (مفيش ترجمة شاشة)، ومفيش فيه «من الأول».
- قايمة الجمل واللوج وشكل صف الأزرار في Lite لسه مختلفين عن الأساسي.
- جرّب الشيت في المشغّل الأساسي كمان، لأن كوده اتنقل لملف مشترك.

<details><summary>التفاصيل التقنية</summary>

- `TrLaneUi` + `TrLaneHost` (ملف جديد): الشيت و`laneStartFlow` و`trTranslatorSheet` و`trToolsSheet` و`modelsPick` و`visualModelPick` اتنقلوا من `Player`. أي مشغّل جديد بينفّذ `TrLaneHost` بس.
- `NvTrImpl.LiteHost` · `NvTrApi.settings/marksView/marksShow` · `NvTrMarks` جوه `CustomSeekbar` · `DualProgress.marksOnly`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2137.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HtmlUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/NvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/CapsulePlayerControls.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/components/CustomSeekbar.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2136-run579` (للرجوع: Actions ← Rollback)
