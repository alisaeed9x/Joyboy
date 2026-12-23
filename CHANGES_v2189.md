# Joyboy v2189 — إصلاح كراش التنزيلات (فوق v2188)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- التطبيق كان بيقع (WorkManager is not initialized) وقت شغل التنزيلات → بيتهيّأ دلوقتي من أول ما يفتح.

<details><summary>التفاصيل التقنية</summary>
clint/util/ClintWork (جديد)، ClintExit، DownloadScheduleMonitor، QuiverGuardAutoUpdater، JoyApp.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2189.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadScheduleMonitor.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardAutoUpdater.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/util/ClintExit.kt
➕ أضاف:  clint/src/main/java/com/jhaiian/clint/util/ClintWork.kt
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2188-run631` (للرجوع: Actions ← Rollback)
