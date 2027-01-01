# Joyboy v1518 — مفاتيح وبرومبتات جيميناي بقت مملوكة للمحرك بالكامل (فوق v1517)

> **ما اتعملش compile ولا اتجرّب على جهاز.** البيلد على GitHub هو الفيصل.

## 🐞 اتصلح
- مفاتيح جيميناي (أساسي/إضافي/احتياطي/بصري) وإعدادات توزيعها كانت متسجّلة في مساحة عامة مشتركة — اتنقلت لمساحة المحرك الخاصة، وكل مكان بيقراها أو يكتبها (الإعدادات · التلفزيون · النسخة السرية · الباك أب · التعرّف على الأغاني) بقى بيعدّي على المحرك نفسه. لو محرك تاني اتضاف مستقبلًا مفيش أي تداخل في المفاتيح.
- برومبتات جيميناي (القوالب والبلوكات) كانت بتتبني من المشغّل ومحتواها في ملف عام — دلوقتي المحرك بيبني برومبتاته بنفسه ومحتواها عايش في ملفاته.
- قوالب البرومبتات نفسها اتنقلت من assets/prompts لـ assets/engines/gemini/prompts (ملفات المحرك في مساحته). تعديلاتك المحفوظة على أي قالب شغالة زي ما هي — مفاتيحها ماتغيّرتش.
- زرار «📝 البرومبتات» اتنقل من قسم «مسرد المصطلحات» في الإعدادات العامة لقسم «🤖 الموديل والسرعة» في إعدادات جيميناي.

## ⚠️ خد بالك
- مفاتيحك الحالية هتتنقل تلقائيًا أول ما التحديث يفتح، ولو رجّعت نسخة احتياطية قديمة مفاتيحها هتتنقل هي كمان لمكانها الصح — مفيش حاجة هتضيع.
- المزامنة مع التلفزيون والنسخة السرية شغالة بنفس الأسماء القديمة — نسخة أقدم على التلفزيون تفضل متوافقة.
- «موديل» جيميناي و«وضع المفاتيح» (kmode) بقوا كمان مملوكين لجيميناي (e.gemini.model / e.gemini.kmode) مع هجرة تلقائية — قيمك الحالية هتتنقل لوحدها.
- البريستات بتكتب دلوقتي في مساحة المحرك المالك: تطبيق بريست وهو محرك تاني مختار مابيغيّرش اختيارات جيميناي، والعكس.
- جرّب على جهازك: حفظ مفتاح من الإعدادات · التعرّف على أغنية من غير مفتاح · الباك أب والاستعادة · المزامنة مع التلفزيون · فتح محرر البرومبتات من قسم الموديل.

<details><summary>التفاصيل التقنية</summary>

- EngineCfg.LEGACY + legacyTarget: هجرة دائمة لسبع حقول (keys/extra/backup/viskeys/keymodes/nmain/nback) ← e.gemini.*، وBackup.apply بيترجم الأسماء القديمة عند الاستعادة.
- EnginePlug.syncKeyFields + EngineRegistry.syncFieldMap: خريطة سلك←مفتاح معلنة من المحرك؛ RemoteClient/TvLink/KeyVault بيستخدموها وأسماء السلك ثابتة.
- GemKeys.list/all/roles وEngGemPlug/EngGemSettings/EngGemKeyDialog/EngGemLlm/EngGemEngine/MusicUi/Backup كلهم على المساحة أو واجهة المحرك.
- PromptPack + PromptBuilder اتنقلوا Core.kt ← ModePrompts.kt؛ EngineSessionArgs بيحمل readAsset بدل PromptBuilder؛ Player/BgTranslate بيمرّروا قارئ بس وEngine بيبني جواه.
- 10 اختبارات عزل حقيقية جديدة (مفاتيح R4) على FakePrefs في EngineIsolationTest.
</details>

## 🔌 فصل إضافي (خطة الفصل W1/W2)
- رابط التلفزيون `/keys` بقى بيحمل اسم المحرك (`engine`) — محرك غير معروف بيرجع 403 `unknown_engine` من غير ما يكتب حاجة، والحقول بتتكتب في مساحة المحرك المعلن بس. الحمولة القديمة (من غير اسم محرك) لسه شغالة بأسبقية جيميناي زي زمان.
- `Prompts.kt` بقى تفويض خالص لعقد المحرك — كتالوج البرومبتات كله اتنقل من `ModePrompts.kt` (اتحذف) لملف المحرك `EngGemPrompts.kt`.
- دليلان جديدان: `docs/ENGINE_KEYS_MAP.md` (خريطة مفاتيح كل محرك) و `docs/ENGINE_PROMPTS_MAP.md` (خريطة البرومبتات).


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1518.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
↔ نقل:    app/src/main/assets/prompts/041165e9a5.txt	app/src/main/assets/engines/gemini/prompts/041165e9a5.txt
↔ نقل:    app/src/main/assets/prompts/147a96f305.txt	app/src/main/assets/engines/gemini/prompts/147a96f305.txt
↔ نقل:    app/src/main/assets/prompts/18503484c5.txt	app/src/main/assets/engines/gemini/prompts/18503484c5.txt
↔ نقل:    app/src/main/assets/prompts/2ac8dfb83f.txt	app/src/main/assets/engines/gemini/prompts/2ac8dfb83f.txt
↔ نقل:    app/src/main/assets/prompts/2ea346200e.txt	app/src/main/assets/engines/gemini/prompts/2ea346200e.txt
↔ نقل:    app/src/main/assets/prompts/2f32d20392.txt	app/src/main/assets/engines/gemini/prompts/2f32d20392.txt
↔ نقل:    app/src/main/assets/prompts/308084ade0.txt	app/src/main/assets/engines/gemini/prompts/308084ade0.txt
↔ نقل:    app/src/main/assets/prompts/3d19e43687.txt	app/src/main/assets/engines/gemini/prompts/3d19e43687.txt
↔ نقل:    app/src/main/assets/prompts/3dabbcd59c.txt	app/src/main/assets/engines/gemini/prompts/3dabbcd59c.txt
↔ نقل:    app/src/main/assets/prompts/4b266790c1.txt	app/src/main/assets/engines/gemini/prompts/4b266790c1.txt
↔ نقل:    app/src/main/assets/prompts/5912adf9a3.txt	app/src/main/assets/engines/gemini/prompts/5912adf9a3.txt
↔ نقل:    app/src/main/assets/prompts/5a17b33b5d.txt	app/src/main/assets/engines/gemini/prompts/5a17b33b5d.txt
↔ نقل:    app/src/main/assets/prompts/66d90cf29e.txt	app/src/main/assets/engines/gemini/prompts/66d90cf29e.txt
↔ نقل:    app/src/main/assets/prompts/6e94754cc1.txt	app/src/main/assets/engines/gemini/prompts/6e94754cc1.txt
↔ نقل:    app/src/main/assets/prompts/713cc42353.txt	app/src/main/assets/engines/gemini/prompts/713cc42353.txt
↔ نقل:    app/src/main/assets/prompts/7161a5325d.txt	app/src/main/assets/engines/gemini/prompts/7161a5325d.txt
↔ نقل:    app/src/main/assets/prompts/753eb3b77c.txt	app/src/main/assets/engines/gemini/prompts/753eb3b77c.txt
↔ نقل:    app/src/main/assets/prompts/7a492a2b05.txt	app/src/main/assets/engines/gemini/prompts/7a492a2b05.txt
↔ نقل:    app/src/main/assets/prompts/8d1ebe8446.txt	app/src/main/assets/engines/gemini/prompts/8d1ebe8446.txt
↔ نقل:    app/src/main/assets/prompts/_pack.txt	app/src/main/assets/engines/gemini/prompts/_pack.txt
↔ نقل:    app/src/main/assets/prompts/a31e61a635.txt	app/src/main/assets/engines/gemini/prompts/a31e61a635.txt
↔ نقل:    app/src/main/assets/prompts/a5f027f7d4.txt	app/src/main/assets/engines/gemini/prompts/a5f027f7d4.txt
↔ نقل:    app/src/main/assets/prompts/ab53a71ac5.txt	app/src/main/assets/engines/gemini/prompts/ab53a71ac5.txt
↔ نقل:    app/src/main/assets/prompts/analyze_chars.txt	app/src/main/assets/engines/gemini/prompts/analyze_chars.txt
↔ نقل:    app/src/main/assets/prompts/b0192f8d59.txt	app/src/main/assets/engines/gemini/prompts/b0192f8d59.txt
↔ نقل:    app/src/main/assets/prompts/b858ec6af6.txt	app/src/main/assets/engines/gemini/prompts/b858ec6af6.txt
↔ نقل:    app/src/main/assets/prompts/bca9c9749b.txt	app/src/main/assets/engines/gemini/prompts/bca9c9749b.txt
↔ نقل:    app/src/main/assets/prompts/c20d405dba.txt	app/src/main/assets/engines/gemini/prompts/c20d405dba.txt
↔ نقل:    app/src/main/assets/prompts/c2ca012763.txt	app/src/main/assets/engines/gemini/prompts/c2ca012763.txt
↔ نقل:    app/src/main/assets/prompts/c5c3fd9acd.txt	app/src/main/assets/engines/gemini/prompts/c5c3fd9acd.txt
↔ نقل:    app/src/main/assets/prompts/ceb33a2414.txt	app/src/main/assets/engines/gemini/prompts/ceb33a2414.txt
↔ نقل:    app/src/main/assets/prompts/ctx.txt	app/src/main/assets/engines/gemini/prompts/ctx.txt
↔ نقل:    app/src/main/assets/prompts/d0f1c0078e.txt	app/src/main/assets/engines/gemini/prompts/d0f1c0078e.txt
↔ نقل:    app/src/main/assets/prompts/ec5457a5be.txt	app/src/main/assets/engines/gemini/prompts/ec5457a5be.txt
↔ نقل:    app/src/main/assets/prompts/f14ea5be81.txt	app/src/main/assets/engines/gemini/prompts/f14ea5be81.txt
↔ نقل:    app/src/main/assets/prompts/index.json	app/src/main/assets/engines/gemini/prompts/index.json
↔ نقل:    app/src/main/assets/prompts/pronoun_fix.txt	app/src/main/assets/engines/gemini/prompts/pronoun_fix.txt
↔ نقل:    app/src/main/assets/prompts/roster_base.txt	app/src/main/assets/engines/gemini/prompts/roster_base.txt
↔ نقل:    app/src/main/assets/prompts/roster_chars.txt	app/src/main/assets/engines/gemini/prompts/roster_chars.txt
↔ نقل:    app/src/main/assets/prompts/roster_gloss.txt	app/src/main/assets/engines/gemini/prompts/roster_gloss.txt
↔ نقل:    app/src/main/assets/prompts/tpl_translate.txt	app/src/main/assets/engines/gemini/prompts/tpl_translate.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Backup.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BackupCodec.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BgTranslate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngEcho.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemKeyDialog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemKeys.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemLlm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
↔ نقل:    app/src/main/java/com/tttt/subtitler/ModePrompts.kt	app/src/main/java/com/tttt/subtitler/EngGemPrompts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemSettings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineCfg.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeyVault.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Presets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Prompts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PromptsUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
✏️ عدّل:   app/src/test/java/devtests/enginetest/EngineTest.kt
✏️ عدّل:   app/src/test/java/devtests/modepromptstest/ModePromptsTest.kt
✏️ عدّل:   app/src/test/java/devtests/phaseetest/PhaseETest.kt
➕ أضاف:  docs/ENGINE_KEYS_MAP.md
➕ أضاف:  docs/ENGINE_PROMPTS_MAP.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1517-run327` (للرجوع: Actions ← Rollback)
