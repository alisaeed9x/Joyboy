# v1497

> **ما اتجرّبش على جهاز.** S6 من خطة فصل المحرك: كود جيميناي انتقل من `Core.kt` لملفات المحرك. نقل حرفي من غير تغيير منطق.

1. [تحسين] `Api` و`StreamSubs` و`NoKey` و`ApiErr` اتنقلوا لـ `EngGemApi.kt`، و`Pool` لـ `EngGemPool.kt`، و`Quota` لـ `EngGemQuota.kt`، و`KeyMode`/`KeyModes` لـ `EngGemKeyModes.kt`، و`Models`/`Overload` (من `Models.kt`) لـ `EngGemModels.kt`.
2. [تحسين] ربط الكوتة وهجرات الموديل ووضع المفاتيح اتنقل من `Cfg.init` لـ `GemPlug.attach()` (بيتنادى من `EngineRegistry.attach()`).
3. [حذف] `Models.kt` (اتحوّل لـ `EngGemModels.kt`).


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1497.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemApi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemKeyModes.kt
↔ نقل:    app/src/main/java/com/tttt/subtitler/Models.kt	app/src/main/java/com/tttt/subtitler/EngGemModels.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemPool.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemQuota.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1496-run306` (للرجوع: Actions ← Rollback)
