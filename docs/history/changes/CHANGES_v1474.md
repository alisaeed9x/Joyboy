# v1474 — إصلاح بناء v1473 (فوق v1473)

> **ما اتجرّبش على جهاز.** v1473 فشل بناؤه بخطأ نوع في PageSettings.kt.

1. [إصلاح] `inst[act] = this` في PageGear كان جوه `apply` بتاع الـIconTextView فكان `this` هو الـView مش PageGear (Argument type mismatch). اتنقل لبلوك `init` بتاع PageGear. مفيش تغيير في السلوك المقصود لـv1473.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1474.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PageSettings.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1473-run283` (للرجوع: Actions ← Rollback)
