# Joyboy v2115 — إصلاح فشل البيلد (فوق v2114)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- البيلد كان بيفشل من نسخة v2111 بسبب اسم دالة مكرر في كروت فيديوهات المتصفح. اتغيّر الاسم، ومفيش تغيير في سلوك التطبيق.

<details><summary>التفاصيل التقنية</summary>

- `MediaVideoCards.kt`: `cardDuration` (الإنترنال بتاعة الترتيب، v2111) اتسمّت `cardSortDuration` عشان تعارض `cardDuration` الخاصة بالنص.
- `MediaCaptureDialog.kt`: الاستدعاء اتحدّث.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2115.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaVideoCards.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2114-run556` (للرجوع: Actions ← Rollback)
