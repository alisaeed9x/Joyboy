# v1505

> **ما اتجرّبش على جهاز.** نقل كود بدون تغيير سلوك المفروض (R2: الشاشة العامة ماتعرفش جيميناي).

1. [تحسين] `EngineSettingsUi` + `EnginePlug.settingsSection()`: قسم المفاتيح والموديل وجلب الموديلات واختبار السرعة وتبويب المفاتيح (أساسي/احتياطي/إضافي/بصري) اتنقل من `Main.kt` لـ`EngGemSettings.kt` (`GemSettings`). `Main.kt` بقى بيسأل المحرك المختار بس. محرك من غير قسم (إيكو) مابيظهرش له قسم.
2. [تحسين] ملحوظة: القسم بيتبني مرة عند فتح شاشة الإعدادات بالمحرك المختار وقتها؛ لو بدّلت المحرك لازم تفتح الإعدادات تاني.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1505.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemSettings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1504-run314` (للرجوع: Actions ← Rollback)
