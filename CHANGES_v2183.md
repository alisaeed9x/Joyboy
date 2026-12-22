# Joyboy v2183 — زرار الطوارئ بيستجيب فورًا (فوق v2182)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- زرار الطوارئ الأحمر كان بياخد وقت على ما يبان تأثيره → بقى أول ما تدوس الشاشة تتغطّى والفيديو يقف، والمسح يكمّل وراها وبعدين تظهر الصفحة الرئيسية.

## ⚠️ خد بالك
- لو ميزة استرجاع آخر جلسة شغّالة، الغطا ممكن يفضل ثانية أو أكتر لحد ما النسخة تتحفظ.

<details><summary>التفاصيل التقنية</summary>
MainActivity.panicSession/panicSessionNow، JoyHost.panicQuick، JoyApp.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2183.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2182-run625` (للرجوع: Actions ← Rollback)
