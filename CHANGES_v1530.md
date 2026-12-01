# v1530 — إعادة تصميم الأوضاع (صوتي / بصري / هجين) + توحيد المفاتيح

التغييرات (بتصميم علي — ملاحظات صوتية ١٥:٠٨–١٥:١٨):

1. **الأوضاع التلاتة رجعت شغّالة**: شاشة «طريقة الترجمة» فيها قسم «🎯 المصدر» — 🎙 صوتي بس / 👁 بصري بس / 🎙+👁 هجين. الاختيار كان ميت من v427 (أي اختيار كان بيتحوّل لصوتي) — دلوقتي بيتحفظ وبيشتغل بالظبط.
2. **رابط زرار «ترجم» بالمحرك (الأولوية القصوى)**: قرار البدء بقى في نقطة واحدة — صوتي بس = محرك الصوت بس · بصري بس = الوضع البصري بس من غير أي صوت · هجين = الاتنين يشتغلوا مع بعض من نفس الضغطة. وعليه اختبار CI جديد بيتأكد إن كل وضع بيوصّل لمحركه بالظبط ولا غيره (اختبار قرار البدء + تقسيم المفاتيح + الهجرة).
3. **الهاردسب بقى خانة جوه الوضع البصري** (مابقتش وضع لوحدها): خانة «📝 ترجمة الهاردسب كمان» في لوحة المحرك — **الافتراضي مفعّلة** (اختياري أنا، قولّي لو عايزها مقفولة افتراضيًا). مفعّلة = البصري بيترجم الهاردسب المحروق كمان · مش مفعّلة = بيترجم كل نص على الشاشة عدا الهاردسب. المسار المنفصل القديم (حلقة + ملف + برومبت + عقد الهاردسب) اتمسح من الكود بالكامل.
4. **المفاتيح اتوحّدت**: مفيش «مفاتيح الوضع البصري» المنفصلة تاني (اتشالت من الإعدادات والتلفزيون والنسخ الاحتياطي). صوتي بس أو بصري بس = كل المفاتيح · هجين = ٧٥٪ للصوت و٢٥٪ للبصري (البصري بياخد آخر القايمة؛ مفتاح واحد بيخدم الاتنين). مفاتيح البصري القديمة بتنضم تلقائيًا للقايمة الموحدة أول ما التطبيق يفتح.
5. **البداية من مكان التشغيل**: زرار «ترجم» في بصري بس بيشغّل البصري من مكان التشغيل الحالي — ولو فيه نتايج محفوظة للفيديو بيسألك «📍 من مكان التشغيل ولا 🔁 من الأول؟» (نفس فكرة سؤال الصوت). مفيش أي بدء صامت من الصفر.
6. **مفيش تشغيل تلقائي للبصري من جلسة قديمة**: حالة الهاردسب القديمة كانت بتشغّل البصري لوحدها مع فتح الفيديو — اتلغت.
7. **الهجرة**: «البصري التلقائي» القديم ← هجين · الهاردسب لوحده القديم ← بصري بس مع الخانة مفعّلة. مفيش إعدادات بتتضمر.

⚠ ما اتجرّبش على جهاز — اللي اتأكد: فحص الكود + اختبارات CI (الهجرة + قرار الزرار + تقسيم المفاتيح). اللي محتاج تجربة على جهازك: تشغيل كل وضع من التلاتة بزرار «ترجم»، وخانة الهاردسب، وسؤال «من هنا ولا من الأول» البصري.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1530.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BackupCodec.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/EngGemHardsub.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemKeys.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemLlm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPool.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemSettings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineCfg.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Presets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SourceMode.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VisualMode.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1529-run338` (للرجوع: Actions ← Rollback)
