# Joyboy v1519 — الوضعان البصريان + اختيار المحرك البصري صراحة (فوق v1518)

> **ما اتعملش compile ولا اتجرّب على جهاز.** البيلد على GitHub هو الفيصل.

## ✨ الجديد
- في شيت الترجمة بتاع جيميناي، جنب «تفريغ بس»، ظهر مفتاحين جداد:
  - **👁 تشغيل الوضع البصري**: بيقرا النصوص المكتوبة في الصورة (لافتات · عناوين · كروت) ويترجمها جنب الترجمة الصوتية.
  - **📝 جيميناي هارد سب**: بيترجم الترجمة المحروقة على الفيديو بس — دفعات 60 فريم كل 3 ثواني، والترجمة الصوتية بتقف خالص طول ما هو شغّال (مفيش باتشات ولا تفريغ ولا بريستات سرعة في اللوحة). المفتاحين ممنوع يشتغلوا مع بعض: تشغيل واحد بيطفّي التاني.
  - **🌐 لغة الهاردسب**: خانة نصية تحت المفتاحين — سيبها فاضية واللغة بتتكشف تلقائيًا من أول دفعة.
- زرار «ترجم» والهاردسب شغّال = بيشغّل الهاردسب بدل ما يبدأ ترجمة صوتية. تشغيل الهاردسب والترجمة شغالة بيوقّفها فورًا.
- لو حصل ضغط على مفاتيح جيميناي (خطأ 429): بيستنى 30 ثانية ويعيد نفس دفعة الـ60 فريم بالظبط بنفس الترتيب والتوقيتات — والنتايج مابتتكررش عند الإعادة.
- لو قفزت في الفيديو أو وقّفت الوضع البصري: أي طلب شغّال بيتقطع فورًا ونتيجته مابتتكتبش — التشغيل الطبيعي مهما طال الطلب مابيلغيش حاجة.

## ⚠️ خد بالك
- إعداداتك القديمة بتتنقل لوحدها أول تشغيل: «الوضع البصري التلقائي» (vis_auto) بقى «👁 تشغيل الوضع البصري» في مساحة جيميناي، وأي اختيار قديم لوضع الهارد سب (hard_mode / نوع المصدر) بيتحوّل للمفتاح الجديد. المزامنة مع التلفزيون شغالة بنفس الأسماء القديمة.
- بريست «🔤 ترجمة الهارد سب (بصري بس)» بيشغّل المفتاح الجديد مباشرة.
- جرّب على جهازك: تشغيل/قفل المفتاحين من الشيت · الهاردسب على فيديو بترجمة محروقة · القفز أثناء دفعة · ضغط 429 · الرجوع لترجمة صوتية بعد قفل الهاردسب.

<details><summary>التفاصيل التقنية</summary>

- EngGemHardsub.kt (جديد): الثوابت (INTERVAL_SEC=3 · BATCH_SIZE=60 · WAIT_429_MS=30000) + بناء البرومبت + قراءة الرد + كشف اللغة. validFrame: رقم فريم غير صالح (NaN/كسر/صفر/خارج المدى) بيترفض خالص وبيتحسب — ممنوع clamp.
- EnginePlug: toggles/textSettings/toggleOn/setToggle/textVal/setText/audioBlocked — إعدادات معلنة من المحرك، المشغّل بيرسم بس (R2). GemHardsub عبر LlmReq(image/system/json) وEngineRegistry.visionCall — مفيش HTTP في Player.
- CallOwner: مقبض إلغاء مملوك لجلسة الوضع البصري — stop/seek بيقطع طلبات الجلسة دي بس (مش جلسة تانية ولا خط الصوت). onPositionDiscontinuity بيتصنّف: seek المستخدم (1/2) بس اللي بيبطّل، الانتقال التلقائي/الداخلي لأ (VisualMode.seekInvalidates).
- إعادة 429: انتظار 30ث قابل للإلغاء ثم si=0 (إعادة الدفعة كلها)؛ الدمج idempotent (HMap dedupe + rebuildEvents).
- الهجرة الدلالية في EngineCfg.migrate: tr_vkind=hard/hard_mode=1 ← e.gemini.hardsub · tr_src=visual/hybrid وvis_auto ← e.gemini.visual_on — idempotent وبتشتغل كل بدء + حارس «ممنوع الاتنين مع بعض». سلك التلفزيون: vis_auto/hard_mode أسماء ثابتة في syncKeyFields (R8).
- سطر العرض للهاردسب: x=0.5 · y=0.92 · w=0.85 · h=0.08 من غير خلفية.
- 14 اختبار عزل جديد: الهجرة (6) + التعارض (3) + validFrame (2) + idempotency الكاش + CallOwner بمالكين + تصنيف القفز (4). قيد معروف: قراءة JSON الكاملة (GemHardsub.parse) مابتتختبرش في اختبارات JVM (org.json معطّل فيها) — السياسة مستخرجة في validFrame ومغطاة، وباقي القراءة اتمراجع بالكود.
</details>

## 👁 سياسة المحرك البصري (خطة الفصل W3)
- إعداد جديد `visual_engine_id`: تقدر تختار صراحة المحرك البصري من ⚙ الترجمة ← 👁 المحرك البصري (بيظهر لما يكون في أكتر من محرك بيقرا الصور).
- مفيش رجوع صامت لجيميناي خالص: اختيار صريح غير معروف أو محذوف أو مابيدعمش الصور بيطلع رسالة خطأ واضحة بتوضح السبب، والافتراضي (المحرك الحالي) بيتطبق بس لما مفيش اختيار صريح.

## 🔧 إصلاح بيلد
- CoverageTest: بيمرّر قارئ assets مباشرة `{ "" }` لـ Engine بدل `PromptBuilder { "" }` بعد ما PromptBuilder بقى كلاس (خطأ كومبايل اختبارات ظهر في CI بعد v1518)


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1519.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemApi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGemHardsub.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemLlm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineCfg.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SourceMode.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VisualMode.kt
✏️ عدّل:   app/src/test/java/devtests/coveragetest/CoverageTest.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1518-run328` (للرجوع: Actions ← Rollback)
