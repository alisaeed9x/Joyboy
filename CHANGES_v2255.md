# Joyboy v2255 — بث التلفزيون ما يقفش، والسجل ما يترعشش (فوق v2254)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الفيديو من الموبايل على التلفزيون كان بيقف عند حتة ويفضل يحمّل لحد ما تفتح التطبيق → الموبايل بقى يستنى التلفزيون بدل ما يقطع عليه بعد ثواني.
- صفحة السجل كانت بترعش وتتنطّط وهي بتتحدّث → بقت ثابتة.

## ✨ جديد
- أول ما تبعت فيديو من الموبايل للتلفزيون ممكن يطلب منك «تجاهل توفير البطارية»: دوس «فعّل» وبعدين «سماح».

## ⚠️ خد بالك
- جرّب على الهوت سبوت: شغّل فيديو طويل من الموبايل، اخرج من التطبيق، وسيبه يعدّي المكان اللي كان بيقف عنده.

<details><summary>التفاصيل التقنية</summary>
CastServer write watchdog 15s → 10min · PlayTarget.send: PermAsk.battery · HistRails: أول دفعة متزامنة، بلا fade، ارتفاع محجوز لصف التلفزيون
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2255.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CastServer.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HistRails.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PermAsk.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayTarget.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2254-run698` (للرجوع: Actions ← Rollback)
