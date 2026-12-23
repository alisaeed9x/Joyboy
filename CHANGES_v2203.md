# Joyboy v2203 — من غير إشعار «اكتمل التنزيل» للتحديث (فوق v2202)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🗑️ اتشال
- إشعار «اكتمل التنزيل» اللي كان بيظهر فوق بعد تنزيل تحديث البرنامج → اتشال، ونافذة التثبيت تظهر لوحدها. باقي التنزيلات إشعارها زي ما هو.

## ⚠️ خد بالك
- لو خرجت من البرنامج والتحديث بينزل، مش هيجيلك إشعار إنه خلص. افتح البرنامج وهيسألك تثبّت.

<details><summary>التفاصيل التقنية</summary>
DownloadNotificationHelper.showCompleteNotification: تخطّي الملفات اللي اسمها JoyboyUpd-.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2203.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadNotificationHelper.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2202-run646` (للرجوع: Actions ← Rollback)
