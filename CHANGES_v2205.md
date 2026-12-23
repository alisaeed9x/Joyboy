# Joyboy v2205 — اللوج العام مابقاش بيتمسح (فوق v2204)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- اللوج العام كان بيبدأ من جديد كل ما تقفل البرنامج، والزرار الأحمر بيمسحه → بقى بيكمّل بعد القفل والتحديث والزرار الأحمر.

## ✨ جديد
- كل جلسة ليها خط فاصل برقمها وتاريخها ونسخة البرنامج، ولما تحدّث بيتكتب من أنهي نسخة لأنهي. الأحدث تحت.

## ⚠️ خد بالك
- الروابط وأسماء ملفات الفيديو بتتشال من اللوج العام. بس ممكن اسم أو عنوان يفلت لو مكتوب بشكل مش متوقع.
- لو مسحت البرنامج أو «مسح البيانات» من إعدادات الموبايل، اللوج هيتمسح.
- باقي سجلات اللوج لسه الزرار الأحمر بيمسحها زي الأول.
- لو اللوج كبر قوي، أقدم جزء فيه بيتشال.

<details><summary>التفاصيل التقنية</summary>
LogStore (general_log.txt، scrub، generalText) · Player / LogArchiveUi / PlyNvTr / BatchExport · panic_registry و PANIC_RULES.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2205.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BatchExport.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchiveUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogStore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
✏️ عدّل:   dev-tests/panic_registry.txt
✏️ عدّل:   docs/OPEN.md
✏️ عدّل:   docs/PANIC_RULES.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2204-run648` (للرجوع: Actions ← Rollback)
