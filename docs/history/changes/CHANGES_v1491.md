# v1491

> **ما اتجرّبش على جهاز.** S1 من خطة فصل المحرك عن المشغّل (JOYBOY_ENGINE_SEPARATION_PLAN.md). السلوك مطابق للقديم.

1. [ميزة] `EngineApi.kt`: عقد المحرك `EnginePlug` (معرّف · اسم · أيقونة · أوضاع WAV/AAC/تفريغ بس · `EngineCaps` للقدرات · بريستات السرعة).
2. [ميزة] `EngineRegistry.kt` بديل `EngineBlocks`: `ALL` و`byId` و`current()` بتقرا `engine_id` من الإعدادات (فاضي أو غير معروف = أول محرك مركّب = جيميناي) و`select()` و`translatePlan` و`transcribePlan` و`applySpeedPreset` (أسماء أكشنات `tr_gem_*` القديمة بتفضل شغّالة كـalias دائم في الريجستري).
3. [ميزة] `EngGemPlug.kt`: جيميناي هو أول `EnginePlug` (`GemPlug`) بنفس المعرّفات والأوضاع والبريستات القديمة.
4. [تحسين] اختيار المحرك في شاشة «المحرك والترجمة» بقى بيكتب `engine_id` عن طريق `EngineRegistry.select` (كان بيتجاهل الاختيار وبيرجّع جيميناي).
5. [حذف] `EngineBlocks.kt` اتمسح بالكامل، وكل استدعاءاته في `Player.kt` بقت على `EngineRegistry`.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1491.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngineApi.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/EngineBlocks.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1490-run300` (للرجوع: Actions ← Rollback)
