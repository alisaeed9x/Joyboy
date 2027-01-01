# Joyboy v2398 — كلمات أسرع من مصادر أكتر، وغلاف مايختفيش (فوق v2397)

> **ما اتعملش compile على الكمبيوتر ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- «المصادر اتأخرت»: المصادر بقت تتسأل كلها مع بعض، والبحث مابيقفش بعد 12 ثانية.
- الكلمات مابتستناش التعرّف على المغني. بتبدأ على طول باسم الملف، بالمغني ومن غيره.
- الكلمات اللي من غير توقيت بتظهر على طول، والتوقيت بيتظبط بعدها.
- غلاف الأغنية المحفوظ بيتعرض من غير ما يتجاب تاني، ومابيتمسحش غير لو الاسم اتغيّر. ولو الجديد مالقاش، القديم يفضل.
- التعرّف على نفس الاسم مابقاش يمسح الكلمات.

## ✨ جديد
- مصادر كلمات زيادة: NetEase و Kugou و Genius.

## 🗑️ اتشال
- سؤال جيميناي عن كتابة وتوقيت الكلمات، والتوقيت التلقائي بجيميناي.

<details><summary>التفاصيل التقنية</summary>
Lyrics (fanOut, searchPairs, gens, onSynced)، LyricsApi (netease/kugou/genius)، MusicUi (fetchArt يقرا trackart، applyNow، artold_).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2398.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Lyrics.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LyricsApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2397-run802` (للرجوع: Actions ← Rollback)
