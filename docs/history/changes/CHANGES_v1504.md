# v1504

> **ما اتجرّبش على جهاز.** فصل ما تبقى من المواضع العامة عن جيميناي (خطة الفصل R2).

1. [تحسين] `EnginePlug` اتزوّد بـ`modelName()` و`modelDefault` و`quotaRows()` و`netHost` و`engineLabel()` و`defaultKeyMode`، و`EngineKeys.roles()`. جيميناي بيطبّقهم في `EngGemPlug.kt`.
2. [تحسين] `Core.kt` (`Cfg.snapshot`)، `StatsUi`، `KeyStatus`، `TrWizard` (`probeEngine`)، `TrLib.engineLabel`، `Presets`، `RemoteClient`، `NetWait` بقوا بيسألوا المحرك المختار بدل ما ينادوا Api/Models/Quota/KeyMode مباشرة.
3. [تحسين] هجرة المفاتيح v158 اتنقلت من `Core.kt` لـ`GemPlug.attach()`.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1504.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeyStatus.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetWait.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Presets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/StatsUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLib.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1503-run313` (للرجوع: Actions ← Rollback)
