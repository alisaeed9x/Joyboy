# v1494

> **ما اتجرّبش على جهاز. خطر عالي (S4): نقل إعدادات.** القيم القديمة بتتنقل تلقائيًا من غير ضياع، ولو حصلت مشكلة في السرعة أو وضع الصوت أو التسميع المزدوج بعد التحديث قول لي.

1. [ميزة] `EngineCfg.kt`: إعدادات كل محرك بمساحة `e.<id>.<key>`، والمشغّل بيوصلها من `EngineRegistry.cfg()` بس.
2. [تحسين] هجرة دايمة بتشتغل مع كل بدء: `tr_bal` و`tr_one` و`fastmode` و`dual_listen` و`tr_mode_id` بتتنقل لـ `e.gemini.*` بنفس النوع ويتمسح القديم؛ و`tr_engine` بقى `engine_id` (القيمة الافتراضية جيميناي).
3. [تحسين] كل أماكن القراءة والكتابة (المشغّل · المحرك · ويزارد الترجمة · شاشة الإعدادات · بروفايل الترجمة · بريستات السرعة · الاستعادة) اتحوّلت للمساحة الجديدة. القيم المحفوظة في بروفايل الترجمة القديمة (`trp_tr_engine`) بتتجاهل وتتحفظ من جديد.
4. [حذف] `cfgEngineTag` من عقد المحرك، والشرط `tr_engine != off` من المتوازن (المحركات الأوفلاين اتشالت).


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1494.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Engine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngineCfg.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Strict.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrProfile.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1493-run303` (للرجوع: Actions ← Rollback)
