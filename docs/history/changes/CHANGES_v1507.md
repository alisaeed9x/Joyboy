# v1507

1. [تحسين] R2/S5/S6: الوضع المتوازن بقى عبر EnginePlug.balancedRun وواجهة BalancedRun (المشغّل مابقاش يعرف FastTr). FastTr.kt اتحذف وكوده بقى EngGemFast.kt (GemFastTr). GeminiPipe.kt اتحذف وكوده EngGemPipe.kt (GemPipe).
2. [تحسين] R2: اختيار الموديل وعدّاد الكوتة ووضع توزيع المفاتيح وأسماء الموديلات في Player وTrLibUi بقت عبر EnginePlug (hasModelChoice/listModels/setModel/quotaText/applyKeyMode/modelIds). محرك من غير اختيار موديل: المجموعة بتتخفّى.
3. [تحسين] R2: النصوص والتعليقات والأسماء في الشاشات العامة (المشغّل، المعالج، الكلمات، التعرّف على الأغاني، الإعداد الأول وغيرها) مابقتش بتسمّي جيميناي؛ بتستخدم اسم المحرك المختار.
4. [تحسين] S7: ترجمة ملف الترجمة (SubFileTr) بقت بتنده المحرك المختار عبر EngineLlm بدل نداء جيميناي ثابت؛ محرك من غير LLM بيرجّع رسالة واضحة.
5. [تحسين] الإعداد الأول بيحفظ المفتاح في مفاتيح المحرك المختار عبر الواجهة مش بكتابة مباشرة.
6. [ميزة] EngineIsolationTest: اختبارات توجيه الميزات الجانبية (إيكو من غير llm)، الرجوع البصري لجيميناي مع رسالة، بلاغ فشل المحرك المختار، وأسماء بروتوكول tr/tx القديمة.

> **ما اتجرّبش على جهاز.** تعديلات واسعة (نقل أسماء وتوجيه نداءات): البيلد والاختبار هما اللي هيأكدوا الترجمة والتشغيل.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1507.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AudioIO.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Backup.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BatchExport.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BgTranslate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Coverage.kt
↔ نقل:    app/src/main/java/com/tttt/subtitler/FastTr.kt	app/src/main/java/com/tttt/subtitler/EngGemFast.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemKeyDialog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemLlm.kt
↔ نقل:    app/src/main/java/com/tttt/subtitler/GeminiPipe.kt	app/src/main/java/com/tttt/subtitler/EngGemPipe.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Engine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HybridVis.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeyStatus.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LiveCaption.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Lyrics.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetUse.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetWait.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Onboarding.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Pipe.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayTarget.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PrivacyFilter.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SmartGroup.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SongCatch.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SongHint.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SongId.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Strict.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubAlign.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubDual.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubFileTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubStyle.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLib.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLibUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrProfile.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VisualMode.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/WebVideos.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1506-run316` (للرجوع: Actions ← Rollback)
