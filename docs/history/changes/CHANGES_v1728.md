# Joyboy v1728 — المرحلة 1: جدول اختبارات توصيف قرارات الترجمة (فوق v1727)

> **ما اتعملش compile ولا اتجرّب على جهاز.** السلوك مفروض يفضل زي ما هو بالظبط.

## ✨ جديد
- ملف جديد `TrPure.kt`: قرارات الترجمة النقية (المصدر/القسم، خطة البدء، تفريغ ولا ترجمة، سبب منع البدء، قاعدة التلفزيون، ترتيب أسئلة ما قبل البدء) في مكان واحد من غير أي حاجة من أندرويد.
- جدول اختبارات (٢٤٥٧٦ حالة + صفوف مسمّاة) بيشتغل في CI مع بوابة العزل الموجودة، فأي كسر في قرار البدء بيوقّف البيلد.
- عيبين معروفين متثبّتين في الجدول كـ«عيب معروف» (مش بيتصلّحوا في المرحلة دي): «ترجم بـX» مع نوع محفوظ «تفريغ» بتفرّغ، وقيمة المصدر القديمة hardsub لسه بتتقبل. وفيه عيب تالت موثّق بس (بوابة التلفزيون بتتجاوز في مسارات البصري المباشرة) مش في الجدول لأنه مش منطق نقي.

## ⚠️ خد بالك
- مفيش تغيير مقصود في سلوك التطبيق. الأماكن القديمة (`SourceMode` · `trSection` · `TrProfile.kind` · `startBlockReason` · `tvEngineGuard`) بقت تنادي `TrPure` بنفس القرار حرفيًا.
- لو تحب تتأكد على الجهاز (دقيقتين): شغّل ترجمة صوتي عادية، وبعدها بصري بس، وبعدها على التلفزيون لو متاح — المفروض زي الأول بالظبط.

<details><summary>التفاصيل التقنية</summary>

**تقرير المرحلة ١ (حسب الصيغة):**
1. نقاط القرار قبل → بعد: ٥ نسخ منطق (SourceMode.get/startPlan/label · trSection · TrProfile.kind · startBlockReason · شرط tvEngineGuard) ← نسخة واحدة في `TrPure` والباقي بينادي عليها. مفيش حذف لسه (ده في المراحل ٢-٥).
2. ملفات: جديد `TrPure.kt` + `app/kt_manifest.txt`؛ معدّل `SourceMode.kt` `TrProfile.kt` `EngineRegistry.kt` `Player.kt` (٣ مواضع صغيرة) ؛ اختبارات: `devtests/trpuretest/TrPureTable.kt` و`TrPureTableJUnit.kt`، وتوصيل في `EngineIsolationTest.runAll`.
3. تغييرات سلوك مقصودة: صفر.
4. الاختبارات: `TrPureTable.run()` (مصدر/قسم/خطة/ليبل بكل نطاقات الرؤية · kindOf · txSync بالتركيبات الـ٨ · blockReason + كسل فحص الموديل · tvGuard · sectionEnforce · `startDecision` بالمنتج الكامل ٣×٤٠٩٦×٢ مع ٩ ثوابت · ١٦ صف مسمّى · modeOf). متوصّل بخطوة «Engine isolation tests» الموجودة، فمفيش تعديل في build.yml. الغلاف `TrPureTableJUnit` جاهز لو اتضاف في `--tests`.
5. هجرات: لا.
6. مخاطر: عدم الـcompile؛ تفويض `label()` (HARDSUB) رجع نفس النص الثابت. اللي ما اتغطّاش في الجدول لأنه مش نقي: بوابة التعارض `startGateAsk` وقوائم مفاتيح الشيت `sk` (مرحلة ٤-٥ هتولّدها من السجل) والبصري المباشر.
7. مدخل المرحلة ٢: `TrState` — أول خطوة: دمج `tr_section`/`tr_src` عبر `TrPure.sectionOf/normSrc`، وبعدها setter واحد للمحرك (D3) ثم السرعة (D6) والنسخ المكررة `engSync/setSpeedSt/loadEng` (Player.kt ٤٢٤٥–٤٤٢٣).

العيوب المعروفة في الجدول (KNOWN): D-TX · مصدر hardsub القديم · (التلفزيون في المسارات البصرية المباشرة: موثّق في DECISIONS D4، مش نقي فمتغطّاش بالجدول، هيتغطى بحارس CI في المرحلة ٣).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1728.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SourceMode.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrProfile.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TrPure.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
➕ أضاف:  app/src/test/java/devtests/trpuretest/TrPureTable.kt
➕ أضاف:  app/src/test/java/devtests/trpuretest/TrPureTableJUnit.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1727-run393` (للرجوع: Actions ← Rollback)
