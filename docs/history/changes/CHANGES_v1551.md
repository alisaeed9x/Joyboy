# Joyboy v1551 — إصلاح: رجوع الملفات اللي باتش v1550 كتب فوقها (فوق v1550)

> **ما اتعملش compile.** ده إصلاح رجوع، مفيش ميزات جديدة.

## 🐞 اتصلح
- الباتش السابق (اللي اتطبّق كـ v1550، «محرك جروك») اتبنى على نسخة قديمة من الكود (v1528) بينما الريبو كان وصل v1549، فكتب فوق ملفات أحدث. الإصلاح ده بيرجّعها لحالتها في v1549 بالظبط:
  - `EngGroqApi.kt` و`EngGroqPlug.kt` — محرك جروك الحقيقي (v1532) اللي كان موجود أصلًا.
  - `EngineList.kt` — تسجيل محركات جيميناي وجروك وMoon والويشبر (كان اتحوّل لقايمة من اتنين بس).
  - `kt_manifest.txt` — قايمة الملفات الكاملة (كانت ناقصة ملفات، والبيلد كان هيمسحها).
  - `EngineIsolationTest.kt` و`CHANGES_v1529.md` (الأصلي بتاع «المفاتيح مابتتحمرش وقت فصل النت») و`STATUS.txt`.

## 🗑️ اتشال
- `EngGroqSession.kt` و`EngGroqSettings.kt`: ملفين زيادة جُم من الباتش الغلط ومالهمش لازمة (جروك فيه جلسته وإعداداته في الكود الأصلي).

## ⚠️ خد بالك
- جروك موجود فعلًا كمحرك منفصل من v1532، مش محتاج إضافة جديدة.
- `CHANGES_v1550.md` اتولّد أوتوماتيك من الباتش الغلط — سيبته كسجل تاريخ، والإصلاح هو الـv1551 ده.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   CHANGES_v1529.md
➕ أضاف:  CHANGES_v1551.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGroqApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGroqPlug.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/EngGroqSession.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/EngGroqSettings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineList.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1550-run359` (للرجوع: Actions ← Rollback)
