# Joyboy v2309 — الموسيقى على التلفزيون (فوق v2308)

> **ما اتجرّبش على جهاز.**

## 🐞 اتصلح
- أغنية مبعوتة من الموبايل كانت ممكن تفتح كصورة بس → بقت تفتح في مشغّل الموسيقى بالأسطوانة والكلمات.

## ✨ جديد
- حركة انتقال من سطر للي بعده في كلمات الأغنية.
- زرار ⋯ في المشغّل المصغّر على الموبايل: تحكم في تشغيل التلفزيون (تقديم، تكرار، عشوائي، ترجمة، سرعة، حجم).

## ⚠️ خد بالك
- لازم الموبايل والتلفزيون الاتنين يتحدّثوا. ابعت أغنية وشوف هل بتظهر الأسطوانة والكلمات.

<details><summary>التفاصيل التقنية</summary>
PlayTarget.kt (how=audio)، MusicUi.kt (lineIn)، TvMiniCard.kt (tvMenu).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2309.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayTarget.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvMiniCard.kt
➕ أضاف:  docs/refs/tv-player/tv-music-v1.html
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2308-run744` (للرجوع: Actions ← Rollback)
