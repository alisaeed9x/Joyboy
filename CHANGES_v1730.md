# Joyboy v1730 — المرحلة 2a: القسم والمصدر قرار واحد (TrState) · فوق v1729

> **ما اتعملش compile ولا اتجرّب على جهاز.** السلوك مفروض يفضل زي ما هو، ما عدا الإصلاحين المذكورين تحت.

## 🐞 اتصلح
- صف «القسم الافتراضي» في إعدادات الترجمة كان بيغيّر «القسم» من غير ما يغيّر المصدر الفعلي في حالات، فالعنوان والتشغيل يتعاكسوا. دلوقتي القسم بيتحسب من المصدر الفعلي دايمًا، فمفيش حاجة تتخالف.
- تاب صوتي/بصري في الشيت (طولي وأفقي) وأزرار البصري كانت بتكرر نفس كود التبديل ٤ مرات. بقت كلها تنادي مكان واحد.

## ✨ جديد
- ملف `TrState.kt`: مالك القسم والمصدر. القسم مشتق من المصدر المحفوظ بس، والمصدر بيتكتب من مكان واحد.
- اختبارات CI جديدة لقرار تبديل القسم (`TrPure.srcForSection`).

## 🗑️ اتشال
- مفتاح `tr_section` (كان نسخة تفضيل مكررة). بيتمسح مرة واحدة أوتوماتيك عند أول تشغيل.
- وضع «hardsub» القديم اتشال من الكتابة. اللي كان محفوظ عليه بيتحوّل مرة واحدة لـ«بصري» + اختيار «هاردسب بس»، فالشكل والتشغيل زي ما هما.

## ⚠️ خد بالك
- لو كنت مختار «هاردسب بس» جرّب إنها لسه شغّالة بعد التحديث، وبدّل بين صوتي وبصري من الشيت.

<details><summary>التفاصيل التقنية</summary>

- `TrState.kt` (جديد): `source()` · `section()` · `setSource()` (الكاتب الوحيد لـ`tr_src`، بيطبّع القيمة) · `setSection()` · `migrate()` (علم `mig_trstate_2a` يمسح `tr_section` و`trp_tr_section`).
- `TrPure.normSrc`: `hardsub` ← `visual`. `TrPure.srcForSection` جديدة. الـKNOWN رقم 2 اتنقل لحالة عادية في `TrPureTable`.
- `SourceMode.set` · `TrWizard.commitSource` · `TrProfile.restore` بقوا يكتبوا المصدر عن طريق `TrState.setSource`. `TrProfile.keys` شال `tr_section`.
- `Player`: `visualStart` · `trSection` · صف القسم الافتراضي · `setTab` (طولي) · `setMode` (أفقي) · قوايم `sk` (شال `tr_section`).
- `EngGemPlug.attach`: هجرة `mig_nohardsub_v1730` (`tr_src=hardsub` ← `visual` + `e.gemini.vscope=1`) وشال تطبيع `tr_section`. `EngineCfg.migrate`: بقت تكتب بصري + `vscope=1` بدل `hardsub`.
- `LegacyMigrations.run` بينادي `TrState.migrate()`. `app/kt_manifest.txt` اتضاف فيه `TrState.kt`.
- اختبارات: `TrPureTable` (srcForSection + normSrc) و`EngineIsolationTest` (هجرة الهاردسب وقراءة `tr_src=hardsub`).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1730.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineCfg.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LegacyMigrations.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SourceMode.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrProfile.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrPure.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TrState.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
✏️ عدّل:   app/src/test/java/devtests/trpuretest/TrPureTable.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1729-run394` (للرجوع: Actions ← Rollback)
