# v1510

1. [تحسين] R7: لوج المحرك كله بيبدأ بـ [id]. الجلسة بتتبني بمضيف موسوم (EngineRegistry.session وTaggedHost) وكذلك المتوازن (EngineRegistry.tag). نداءات LogStore جوه ملفات المحرك بقت LogStore.eng(id, ...) وerrE(id, ...)، ورقم الطلب بدل «[جيميناي #n]» بقى «[gemini] ... #n».
2. [تحسين] ترحيلات تنظيف المحركات القديمة (مفاتيح وإعدادات Groq وWhisper وغيرها) اتنقلت من Main لوحدة LegacyMigrations.kt بنفس السلوك بالظبط (كل ترحيل بيتعلّم بـ mig_* ومابيشتغلش تاني). Main بينده LegacyMigrations.run() بس.
3. [تحسين] R2: Player ما بقاش بيسأل Overload مباشرة (EnginePlug.overloaded). BgTranslate ما بقاش بيبني Engine بإيده: بيبني الجلسة من المحرك المختار (EngineRegistry.session) ويتعامل معاها كـEngineBackend (headless وonFinished وfatal اتضافوا للعقد).
4. [تحسين] R2: أنواع عقد الجلسة (BatchInfo وTrVersion وSavedPeek) وHost بقوا في EngineApi بدل ما يكونوا جوه كلاس Engine. LocalEngine اتنقل لـEngGemLocal.kt.
5. [ميزة] EngineIsolationTest: اختبار وسم R7 وغياب ضغط مشترك لإيكو.

> **ما اتجرّبش على جهاز.** BgTranslate بقى يمر بالمحرك المختار: الترجمة الخلفية لسه ما اتجرّبتش فعليًا.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1510.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BatchExport.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BgTranslate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BrainCore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngEcho.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemLocal.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineBackend.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/LegacyMigrations.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogStore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Pipe.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Presets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/test/java/devtests/braincoretest/BrainCoreTest.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1509-run319` (للرجوع: Actions ← Rollback)
