# Joyboy v2036 — الشاشة الكاملة في يوتيوب بدوران النظام (زي Skipii) + خطة الأنيميشن (فوق v2035)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## تحسين
- الشاشة الكاملة في يوتيوب (طولي ↔ أفقي) بقت بدوران النظام الأصلي: الشاشة بتلف 90° وهي بتتحول، زي فيديو Skipii اللي علي بعته. كان قبل كده قفزة أو تلاشي بسيط.
- ملف خطة لباقي أنيميشن Skipii (فتح وقفل صفحة الفيديو): `docs/JOYBOY_SKIPII_MOTION_PLAN.md`. ده **ما اتنفّذش** لسه — منتظر موافقة علي على المراحل.

## ⚠️ خد بالك
- لو الدوران طلع وحش على جهازك: أقفل «🔄 أنيميشن تدوير الشاشة في مشغّل يوتيوب» من الإعدادات (هيرجع للتلاشي).
- الميديا المحلية واللينكات لسه بحركة v2015 (تلاشي + تصغير بسيط)؛ التغيير لجلسات يوتيوب بس.

<details><summary>تفاصيل تقنية</summary>

- `Player.kt` `smoothRotation()`: `rotationAnimation` = 0 (ROTATE) لو `ytRotAnimOn()` (كان 2 = JUMPCUT).
- `Player.kt` `hookRotAnim()`: خروج مبكر لجلسات يوتيوب. `onConfigurationChanged`: `Motion.rotCross` بيتخطّى جلسات يوتيوب.
- `exitRotateThen` (340ms) ما اتغيّرش — مناسب لدوران النظام.
- `docs/JOYBOY_SKIPII_MOTION_PLAN.md` جديد.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2036.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  docs/JOYBOY_SKIPII_MOTION_PLAN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2035-run478` (للرجوع: Actions ← Rollback)
