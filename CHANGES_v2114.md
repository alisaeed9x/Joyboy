# Joyboy v2114 — Joyboy يظهر في «تشغيل بواسطة» من مدير الملفات (فوق v2113)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لما تفتح فيديو من مدير ملفات (زي MiXplorer) وتختار «تشغيل بواسطة»، Joyboy ماكانش بيظهر في القايمة. دلوقتي بيظهر، ولما تختاره الفيديو بيتفتح في مشغّل Joyboy.

## ⚠️ خد بالك
- لو إنت مأكّد «Remember» لتطبيق تاني قبل كده، امسح الافتراضي من إعدادات الأندرويد عشان القايمة تظهر تاني.

<details><summary>التفاصيل التقنية</summary>

- `AndroidManifest.xml` (`MainActivity`): intent-filter جديد VIEW بـ`content`/`file` ونوع `video/*` (القديم كان http/https بس).
- `Main.kt` (`handleExternal`): VIEW على content/file بنوع فيديو ← `play("", uri, ...)`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2114.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/AndroidManifest.xml
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2113-run555` (للرجوع: Actions ← Rollback)
