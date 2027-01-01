# Joyboy v2282 — التسجيلات لوحدها بعيد عن الأغاني (فوق v2281)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- صفحة الموسيقى بقت تبدأ بالأغاني جنب بعضها.
- فوق خالص فولدرين: «تسجيلات» و«تسجيلات المكالمات». اللي جواهم مش بيظهر مع الأغاني ولا في البحث ولا في «التالي».
- التسجيلات والمكالمات مابيتجابلهاش غلاف ولا كلمات ولا تعرّف من النت لوحدها.

## ⚠️ خد بالك
- التقسيم من مكان الملف واسمه. راجع الفولدرين: لو أغنية دخلت غلط أو تسجيل فضل برّه، ابعت اسمه.
- الفولدر بيظهر بس لو فيه حاجة.

<details><summary>التفاصيل التقنية</summary>
RecKind.kt (جديد)، LibraryUi (render/bindGridFolder/bindFolder/musicDefaults)، MusicUi (MusicScan.isRec).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2282.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/RecKind.kt
✏️ عدّل:   docs/OPEN.md
➕ أضاف:  docs/refs/model-center/SPEC.md
➕ أضاف:  docs/refs/model-center/mockup.py
➕ أضاف:  docs/refs/model-center/mockup_v2.py
➕ أضاف:  docs/refs/model-center/mockup_v3.py
➕ أضاف:  docs/refs/music-recordings/README.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2281-run724` (للرجوع: Actions ← Rollback)
