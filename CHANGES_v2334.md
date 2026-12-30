# Joyboy v2334 — فيديو الموبايل في المصغّر وحركة التكبير (فوق v2333)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- فيديو الموبايل وهو شغّال: لما تخرج منه بيكمّل في المشغّل المصغّر.
- دوسة على صورته تكبّره من نفس المكان.
- التكبير بقى حركة من الصورة للشاشة كلها، والفيديو العرضي بيلف. ولما تخرج من فيديو الموبايل بيصغر بنفس الحركة.

## ⚠️ خد بالك
- لو خرجت من البرنامج كله، فيديو الموبايل المصغّر بيقف.
- المتخفي والفولدر الآمن والمحتوى المحمي ما بيظهروش في المصغّر. زرار الطوارئ بيقفله.
- لو قفلته بـ✕ بعد ما اتفرّجت فيه شوية، ممكن يفتكر مكان خروجك من الشاشة الكاملة بس.

<details><summary>التفاصيل التقنية</summary>
LocalDock.kt (جديد ومتسجّل في kt_manifest)، Player.kt (localTryDock)، TvMiniBar.kt، TvMiniCard.kt (zoom)، JoyApp.kt.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2333.md
➕ أضاف:  CHANGES_v2334.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/LocalDock.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvMiniBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvMiniCard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvModeFab.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtWatch.kt
✏️ عدّل:   docs/OPEN.md
✏️ عدّل:   docs/PLAYER_FEATURE_MATRIX.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2332-run757` (للرجوع: Actions ← Rollback)
