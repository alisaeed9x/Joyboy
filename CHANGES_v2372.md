# Joyboy v2372 — رجوع التسجيلات وفلتر اللاقط (فوق v2371)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- من جوه «التسجيلات» السهم وسحبة الرجوع مكانوش بيرجّعوا لصفحة الموسيقى. دلوقتي بيرجّعوا خطوة خطوة.
- اللاقط بيخفي من الأساس أي فيديو أصغر من ٣ ميجا أو أقصر من ٧ ثواني.

<details><summary>التفاصيل التقنية</summary>
RecKind, LibraryUi: فولدر الأب كان بنفس مفتاح فولدر التسجيلات. MediaCaptureModels, MediaCaptureSizeFilter.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2372.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RecKind.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureModels.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureSizeFilter.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2371-run783` (للرجوع: Actions ← Rollback)
