# v1416 — المواسير، مرحلة ج (ماسورة جيميناي، صفر تغيير سلوكي)

1. [ميزة جديدة] ملف جديد `GeminiPipe.kt`: ماسورة جيميناي — نقل حرفي لـ `fastSplit` (تقسيم الباتش لطلبين متوازيين) و`fastRace` (سباق المفتاحين) مع ثوابت سريع جيميناي `FAST_SPLIT_SECS`/`FAST_FIRST_SECS`. آلية السريع بتاعت جيميناي بقت مملوكة للماسورة، مش للمحرك.
2. [تحسين] `Engine` بينادي `geminiPipe.fastSplit`/`geminiPipe.fastRace` بدل الدوال الداخلية — نفس الكود حرفيًا، بس المكان اتنقل.
3. [تحسين] `NoSplit` اتنقل لملف الماسورة، و`BadReply` و`Engine.Prep` بقوا ظاهرين للحزمة عشان الماسورة تقدر تستخدمهم.
4. [تحسين] إضافة `com/tttt/subtitler/GeminiPipe.kt` لمانيفست الكتلن.

مفيش أي تغيير في السلوك أو الواجهة — العدّادات واللوج والميجات شغالين زي ما هما (مش داخلين في النقل).


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1416.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Engine.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/GeminiPipe.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1415-run225` (للرجوع: Actions ← Rollback)
