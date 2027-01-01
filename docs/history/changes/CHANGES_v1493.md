# v1493

> **ما اتجرّبش على جهاز.** S3 من خطة فصل المحرك: مفاتيح المحرك بقت جوه الـplug. السلوك والتخزين مطابقين للقديم مع جيميناي (نفس مفاتيح الإعدادات، فمفيش ضياع مفاتيح).

1. [ميزة] `EngineKeys` في `EngineApi.kt` (`all` · `count` · `has` · `add` · `summary`) و`EnginePlug.keys`. تخزين مفاتيح جيميناي ومنطق الإضافة وكشف التكرار بقوا جوه `GemPlug`.
2. [تحسين] المشغّل والموبايل والويزارد بيعدّوا ويضيفوا المفاتيح من `EngineRegistry.current().keys` بدل `Cfg.keys("keys"/"extra"/"backup")`، وعناوين المفاتيح من الـplug.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1493.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1492-run302` (للرجوع: Actions ← Rollback)
