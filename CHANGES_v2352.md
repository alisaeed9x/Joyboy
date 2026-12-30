# Joyboy v2352 — الأغاني ما تفصلش، والجودات بعد الرجوع (فوق v2351)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الموبايل كان ممكن يهدّي الواي فاي والشاشة مقفولة → قفل الواي فاي بقى يشتغل والشاشة مقفولة.
- التلفزيون بيحمّل لحد ١٠ أغاني قدّام، فلو الموبايل فصل يكمّل من اللي عنده (مع العشوائي: اللي بعدها واللي قبلها بس).
- قايمة الجودات ما كانتش بتشتغل لما ترجع لفيديو يوتيوب → بتتجاب لما تدوس HD.

## ⚠️ خد بالك
- خلّي بطارية Joyboy على الموبايل «بدون قيود»، عشان النظام ما يقفلوش في الخلفية.

<details><summary>التفاصيل التقنية</summary>
CastServer WifiLock HIGH_PERF، TvPrefetch (10 قدّام، 300MB)، Player.qualPopFn بيجيب qlist عند الطلب.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2352.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CastServer.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2351-run770` (للرجوع: Actions ← Rollback)
