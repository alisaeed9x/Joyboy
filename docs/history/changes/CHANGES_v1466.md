# CHANGES v1466

1. [إصلاح] كومبايل v1465 (بيلد 811 فشل): Core.kt كان لسه بيشاور على Offline المحذوف — اتشال المرجع.
2. [حذف] Player.kt: كل أقسام ويشبر/أوفلاين/جروك — نصائح ويشبر، اختيار موديل ويسبر وتنزيله، قسم MT المحلي، اختيار المحرك من الإعدادات القديمة، لقطات sk-settings، وفرع runPlanCore الأوفلاين.
3. [حذف] TrWizard.kt: خطوات الأوفلاين كلها (STT/MT المحلي، جاهزية الموديلات، حالة التنزيل) — المعالج بقى جيميناي بس.
4. [حذف] BrainCore.kt: حقول offBrief/offDetail من Snap (تشفير وفك) — مفيش مستهلكين تانيين.
5. [حذف] EngineBackend.kt + RemoteEngine.kt: offlineBrief/offlineDetail/langChanged من الواجهة والتنفيذين وبروكسي engine.langChanged.
6. [حذف] Onboarding.kt: شاشة أول تشغيل بقت مفتاح جيميناي بس — اتشال مفتاح جروك ومسار تنزيل ويسبر.
7. [حذف] Settings.kt/SubStyle.kt/Strict.kt/Core.kt/LinkSession.kt/TvLink.kt/VoiceClean.kt/TrLib.kt/PlayerPad.kt/GhAudio.kt/SubFileTr.kt/HtmlUi.kt/RemoteClient.kt: بقايا مفاتيح وتعليقات وألوان وقوائم بحث خاصة بجروك/ويشبر/أوفلاين.
8. [تحسين] ترحيل جديد mig_groq_offline_wipe: بيمسح مفاتيح وإعدادات جروك/ويشبر/أوفلاين المحفوظة (groq_key, off_model, stt_offline, stt_par, stt_lang, stt_engine) ويحذف مجلدات الموديلات القديمة، ويرجّع أي وضع محفوظ على groq/whisper لجيميناي.

ملحوظة: الكود ده اتفحص آليًا (توازن الأقواس + بحث بقايا شامل على الشجرة كلها) لكنه **ما اتجرّبش على جهاز**.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1466.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BrainCore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Engine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineBackend.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/GhAudio.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HtmlUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LinkSession.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Onboarding.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Strict.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubFileTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubStyle.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLib.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VoiceClean.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1465-run275` (للرجوع: Actions ← Rollback)
