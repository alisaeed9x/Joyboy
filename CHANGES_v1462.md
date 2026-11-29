# v14.62 — حذف كامل: إنستينكت + سلسلة جوجل/FreeLLM/LibreTranslate

1. [حذف] إنستينكت بالكامل: InstinctPipe وTgClient وتسجيل الدخول وإعدادات تليجرام وخيار الماسورة ومكتبة TDLib من gradle
2. [حذف] ملفات FreeLlm وExtTranslate وExtLlm وPublicApis بالكامل
3. [حذف] ترجمة جوجل/LibreTranslate/FreeLLM من Engine وCore وSubFileTr وPlayer وTrWizard (البديل التلقائي وإصلاح اللغة بجوجل ونبذة ويكي والترتيب)
4. [حذف] أوضاع وشبر+Libre وFreeLLM وصفحات المترجم وصف FreeLLM من الواجهة والـ wizard وPlayerPad
5. [حذف] ترجمة نصوص الواجهة الكسولة بـ FreeLlm من I18n
6. [إصلاح] جروك كمترجم بقى معاه نسخة خاصة من نداء chat (GroqPipe) بدل ExtTranslate
7. [تحسين] ترحيل مرة واحدة (mig_del_inst_chain) بيمسح مفاتيح tg_* وfl_* وlibre_* وext_* وtx_order وtr_autoswap وwtr وconv_via ومجلد tdlib ويرجّع mt_tr_mode من instinct لجيميناي
8. [ملاحظة] جروك وويشبر وتبسيط الماسورة فضلوا زي ما هم (مراحل 3 و5 و6 لاحقًا). الكود ده لم يتجرّب ولم يتكمبل بعد


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1462.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Engine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineBackend.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/ExtLlm.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/ExtTranslate.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/FreeLlm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/GroqPipe.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/I18n.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/InstinctPipe.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeyDialog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Offload.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Pipe.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/PublicApis.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Strict.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubFileTr.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/TgClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1461-run271` (للرجوع: Actions ← Rollback)
