# v1503

> **ما اتجرّبش على جهاز.** فصل الميزات الجانبية عن جيميناي (خطة الفصل، المرحلة الأخيرة قبل الإقفال). الاختبارات المتغطية: اختبار العزل في CI فقط.

1. [ميزة] `EngineLlm` / `LlmReq` / `LlmRes` / `LlmErr` في `EngineApi.kt`: مكالمة نص/صوت/صورة عامة، كل محرك بيطبّقها (`EnginePlug.llm`). `EngineRegistry.llm()` بيرجّع محرك الميزات الجانبية المختار لو قدراته تكفي، وإلا null بدون رجوع لمحرك تاني.
2. [ميزة] `EngGemLlm.kt`: تطبيق جيميناي (مفاتيحه وموديلاته جوه ملفات جيميناي بس).
3. [تحسين] تعرّف الأغاني (`SongId`, `FastId`)، الكلمات (`Lyrics`)، الكابشن الحي (`LiveCaption`)، ضبط التوقيت (`SubAlign`)، فلتر الخصوصية (`PrivacyFilter`): بقوا بينادوا `EngineRegistry.llm()` وبيمسكوا `LlmErr` بدل `Api`/`ApiErr`/`Models`. لو المحرك مش بيدعم الميزة بتظهر رسالة «المحرك الحالي (…) مش بيدعم الميزة دي».
4. [تحسين] الوضع البصري (`VisualMode`): بيستخدم المحرك المختار لو بياخد صور (`imageIn`)، وإلا أو لو الطلب فشل بيجرّب جيميناي مرة بنفس الطلب مع رسالة ظاهرة (`EngineRegistry.vision()` / `visionCall`). ده الاستثناء الوحيد من «مفيش رجوع صامت بين المحركات».
5. [تحسين] `Cfg.allMainKeys` و`roleCounts` و`roles` اتنقلوا من `Core.kt` لـ`EngGemKeys.kt` (`GemKeys`). الشاشات المحايدة بتسأل مفاتيح المحرك المختار (`EngineRegistry.current().keys`).


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1503.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemKeys.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemLlm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FastId.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeyStatus.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LiveCaption.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Lyrics.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Onboarding.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Presets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PrivacyFilter.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SongId.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/StatsUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubAlign.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubFileTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvDirect.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VisualMode.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1502-run312` (للرجوع: Actions ← Rollback)
