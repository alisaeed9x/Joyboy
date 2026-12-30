# Joyboy v2351 — موسيقى الموبايل على التلفزيون (فوق v2350)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- قفل شاشة الموبايل كان بيوقّف الأغاني → القايمة بقت تتبعت كلها للتلفزيون وهو اللي بيقلّب.
- التالي والسابق كانوا بطيئين → الأغنية اللي قبلها واللي بعدها بيتحمّلوا على التلفزيون من قبلها.

## ⚠️ خد بالك
- لازم الموبايل والتلفزيون الاتنين يتحدّثوا.
- الموبايل لازم يفضل على نفس الشبكة (الشاشة تتقفل عادي، بس البرنامج ما يتقفلش من الأخيرة).
- القايمة لحد 300 أغنية حوالين اللي اخترتها.

<details><summary>التفاصيل التقنية</summary>
CastServer.publishMore، /music a=list، TvAudio.adopt، MusicEngine.adopt، TvPrefetch.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2351.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CastServer.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaOps.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2350-run768` (للرجوع: Actions ← Rollback)
