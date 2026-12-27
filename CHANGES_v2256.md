# Joyboy v2256 — التلفزيون يكمّل من مكانه، ولوج الكراش يوصل الموبايل (فوق v2255)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الخروج من فيديو على التلفزيون والرجوع له كان بيبدأ من الأول → بقى يكمّل من مكانك.
- لو وقفت فيلم من الموبايل على التلفزيون مدة طويلة، الاتصال ما يتقفلش (لحد 4 ساعات).

## ✨ جديد
- شاشة الكراش السودا اتشالت من التلفزيون: البرنامج بيفتح عادي.
- لوج الكراش بيوصل الموبايل في نافذة «ده لوج التلفزيون» وفيها زرار نسخ.

## ⚠️ خد بالك
- لازم الموبايل يكون مقترن بالتلفزيون قبل كده، والتلفزيون فاتح البرنامج، والاتنين على نفس الشبكة.
- الموبايل والتلفزيون لازم الاتنين يتحدّثوا.
- أول مرة بعد التحديث: مكان الوقوف القديم لفيديوهات الموبايل ممكن ما يرجعش.

<details><summary>التفاصيل التقنية</summary>
TvCrash.kt (جديد) · /crash /crashack · Player: recent.json للملفات كمان + هوية ثابتة cast:name:size · CastServer توكن ثابت
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2256.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CastServer.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CrashLog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PanicVault.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvCrash.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
✏️ عدّل:   dev-tests/panic_registry.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2255-run699` (للرجوع: Actions ← Rollback)
