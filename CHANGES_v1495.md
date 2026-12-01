# v1495

> **ما اتجرّبش على جهاز. خطر عالي (S5): بناء جلسة الترجمة.** السلوك المفروض مطابق للقديم مع جيميناي.

1. [ميزة] `EnginePlug.createSession(EngineSessionArgs)`: المحرك الحالي هو اللي بيبني جلسة الترجمة للفيديو (`GemPlug` بيبني `Engine` جوّاه).
2. [تحسين] `EngineBackend` بقى فيه كل اللي المشغّل بيطلبه: `run` و`persistBlocked` و`onFreshRun` و`origView` و`imported` و`appliedCount` و`clearMarks` و`isApplied` و`restoreBackup` و`toolState` وتنزيل صوت الباتشات (`canExportAudio` و`exportBatchAudio` و`batchOverlapSec`). الجلسات البعيدة بتاخد افتراضيات فاضية.
3. [حذف] `realEngine` اتشال من `Player.kt` (كل استخداماته راحت على `engine`)، وكمان `Live.engine` (ما كانش حد بيقراه).
4. [تحسين] تنزيل الباتشات وZIP اللوج بيشتغلوا على `EngineBackend` مش على `Engine` مباشرة.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1495.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BatchExport.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineBackend.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1494-run304` (للرجوع: Actions ← Rollback)
