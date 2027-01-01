# Joyboy v2155 — الدبلجة بقت خط كامل: ترجمة ← تشكيل ← صوت عربي (Tiny-Voca) ← مزامنة (فوق v2154)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- زرار «🎙 دبلج» بقى بيشتغل بخط كامل مش صوت موبايل: بياخد جمل الترجمة، يشكّلها، يولّد صوت عربي، ويحطّه في وقته بالظبط، ويوطّي صوت الفيديو وقت الكلام.
- **الصوت العربي الأساسي بقى Tiny-Voca** (موديل عربي صغير على الجهاز، ٨ أصوات). كل شخصية بتاخد صوت واحد ثابت طول الفيديو، وبيتغيّر من الإعدادات لو حبيت.
- **ضغطة مطوّلة على زرار الدبلجة** بتفتح إعداداتها: الصوت، محرك الترجمة، التشكيل، مستوى خفض صوت الفيديو، مرونة المزامنة، وقايمة الشخصيات وأصواتها.
- محرك الترجمة بيتغيّر من الإعدادات من غير كود (جيميناي هو الافتراضي).
- التشكيل مرحلة لوحده قبل الصوت، وبيتحفظ النص العادي والمشكول مع بعض.
- موديل Tiny-Voca في «مركز الموديلات» ببطاقة حقيقية: الحجم، الترخيص، والتحميل من المصدر الرسمي مع تحقق بصمة SHA-256.
- اللوج بقى يقول كل مرحلة لوحدها: الترجمة، التشكيل، توليد الصوت، والوقت اللي خدته، وأول جملة صوت ظهرت بعد قد إيه.

## ⚠️ خد بالك
- **لازم تنزّل موديل Tiny-Voca الأول** من «المزيد ← مركز الموديلات» (موديل ≈٢٢ ميجا + مكتبة تشغيل). من غيرهم الدبلجة بتشتغل بصوت الموبايل العربي، والتطبيق بيقولك ده صريح في اللوج وفي سطر الحالة — مش بيسكت.
- **أول تجربة حقيقية على جهازك هي الاختبار الفعلي** لصوت Tiny-Voca: قراءة الموديل وتشغيل الجملة العربية محتاجين تأكيد على الموبايل. لو الجملة طلعت غلط أو مفيش صوت، ابعتلي اللوج وأنا أصلّح.
- فصل الصوت الحقيقي (موسيقى لوحدها وكلام لوحده) لسه مش منزّل — اللي شغال دلوقتي خفض صوت الفيديو وقت الكلام، والتطبيق مايدّعيش إنه بيفصل.
- الوضع الأوفلاين (تفريغ وترجمة على الجهاز) لسه مش متاح؛ الخط متصمم يستقبله بعدين من غير ما يتعاد بناؤه.
- الأصوات الـ٨ أصوات دبلجة اصطناعية جاهزة، مش استنساخ لأصوات الممثلين الأصليين.

<details><summary>التفاصيل التقنية</summary>

- ملفات جديدة: `DubCore.kt` (نموذج البيانات DubSeg/DubSpeaker/DubAsset + عقود الـPlugins) · `DubSet.kt` (المالك الوحيد لمفاتيح dub_* ومكتبة الشخصيات) · `DubArabic.kt` (نقل Kotlin لواجهة الموديل العربية: أرقام + فونيمات + نبر، مطابق لـ code/arabic_frontend.py و code/numbers.py و code/text.py) · `DubTts.kt` (TvLib JNI + TinyVocaTts + AndroidTts + بطاقات ModelDl) · `DubTrans.kt` (EngineDubTrans عبر SubFileTr.translate + LlmTashkeel + NoTashkeel) · `DubUi.kt` (شاشة الإعدادات).
- `Dubber.kt` اتعاد بناؤه كخط: بناء مقاطع → ترجمة (لو النص مش مترجم أو «أعيد الترجمة» مفعّل) → تشكيل → توليد صوت لكل مقطع على حدة بملف WAV وقياس مدة حقيقية → مزامنة بمشغّل صوت لكل مقطع (مفيش QUEUE_FLUSH) مع خفض صوت الفيديو بتدرّج. نفس الواجهة القديمة للمشغّل: toggle/stop/release/marks.
- `svbridge.cpp`: اتضافت جلسة ONNX خام لـTiny-Voca (Java_com_tttt_subtitler_TvLib_*) بنفس `libonnxruntime.so` المنزّلة — مفيش مكتبة جديدة، مفيش تعديل في CMake، مفيش زيادة في حجم الـAPK. المدخلات: tokens/stress int64 [1,N]، voice int64 [1]، speed/pitch_shift/pitch_range float [1]. المخرج audio 24kHz.
- `Player.kt`: سطر واحد اتغيّر (تمرير مفتاح الفيديو للدبلجة) + سطر ضغطة مطوّلة. مفيش منطق دبلجة جوه المشغّل.
- `JoyLayout.kt` + `PLAYER_BUTTONS_CATALOG.md`: زرار `dub` اتسجّل في الكتالوج (trrun · ready).
- `Core.kt`: سطر تسجيل بطاقات موديل الدبلجة. `PanicVault.kt`: فولدر `dub` (كاش الصوت) بيتشال بالزرار الأحمر. `dev-tests/panic_registry.txt`: تسجيل أسماء ملفات الموديل.
- البصمات المثبتة: model.onnx `5e4d26c9…2d1ca` · model.json `e622c35c…31a984` · config.json `22359e75…57f848` · LICENSE `cfc7749b…523d30`.
- البوابات اللي اشتغلت هنا: check_manifest ✅ · check_engine_boundaries ✅ · no_gemini_build ✅ · check_deleted_features ✅ · check_panic_traces ✅ · check_player_door ✅ · check_player_hub ✅. بوابة check_feature_wiring فاشلة بنفس سطورها على HEAD قبل التعديل (مش من الشغل ده).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2155.md
✏️ عدّل:   PLAYER_BUTTONS_CATALOG.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/svbridge.cpp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubArabic.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubCore.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubSet.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubTrans.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubTts.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyLayout.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PanicVault.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   dev-tests/panic_registry.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2154-run597` (للرجوع: Actions ← Rollback)
