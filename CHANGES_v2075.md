# Joyboy v2075 — الطوارئ تفضّي التابات المركونة وتتأكد إن الصفحة جوجل (فوق v2074)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- بعد 🚨 الطوارئ ولما تسيب البرنامج (سحب للهوم أو فتح شاشة تانية) وترجع، كانت ممكن تلاقي المتصفح على آخر صفحة قبل الطوارئ. المتصفح بيركن التابات في الذاكرة لما يتخفّى وبيرجّعها لما ترجع؛ الطوارئ دلوقتي بتفضّي المركونة، وبعد 3 ثواني بتتأكد إن التاب النشط على جوجل (ولو لأ بتحمّله تاني) وبتحفظ الجلسة.

## ⚠️ خد بالك
- لو لسه حصلت، افتح 📜 اللوج بعد ما ترجع وابعتلي سطور «🧠 تاب» اللي فيها، دي بتقول إيه اللي اترجّع وليه.

<details><summary>التفاصيل التقنية</summary>
MainTabDelegate.dropParkedTabs (parkedTabs.remove) · MainActivity.panicSession: dropParkedTabs قبل قفل التبويبات، وفي المؤجّل 3ث: dropParkedTabs + لو url مش google. يتحمّل google + saveTabs(blocking).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2075.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainTabDelegate.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2074-run515` (للرجوع: Actions ← Rollback)
