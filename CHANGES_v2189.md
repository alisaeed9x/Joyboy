# Joyboy v2189 — إصلاح كراش التنزيلات (فوق v2188)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- التطبيق كان بيقع (WorkManager is not initialized) وقت شغل التنزيلات → بيتهيّأ دلوقتي من أول ما يفتح.

<details><summary>التفاصيل التقنية</summary>
clint/util/ClintWork (جديد)، ClintExit، DownloadScheduleMonitor، QuiverGuardAutoUpdater، JoyApp.
</details>
