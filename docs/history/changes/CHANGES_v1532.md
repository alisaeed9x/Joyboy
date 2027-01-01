# v1532 — محركات منفصلة (Groq / Whisper / Moonshine) + مركز الموديلات

1. **محرك Groq منفصل**: تفريغ سحابي (whisper) + ترجمة gpt-oss، بمفاتيحه وبرومبتاته وحالته. مفتاح Groq القديم اتمسح في ترقية قديمة فلازم تدخله تاني (أو يتنقل تلقائي لو لسه موجود).
2. **ويسبر على الجهاز رجع** (whisper.cpp) — بيظهر على arm64 بس، ومخفي تمامًا على غيره. الترجمة بجوجل المجاني (فصحى).
3. **Moonshine تجريبي**: en / ja / zh / ko / ar. الإنجليزي MIT؛ ja/zh/ko/ar رخصتهم غير تجارية (مكتوب على كارت كل موديل).
4. **مركز الموديلات** في «المزيد» ← «📦 مركز الموديلات»: شريط تقدم + الحجم + السرعة + الوقت المتبقي، وحالة محفوظة (التحميل بيكمّل من حيث وقف).
5. **زرار بدء لكل محرك** في نفس المكان؛ بيظهر زرار المحرك المختار بس.
6. **لوج مقروء لكل محرك** (علامة اسم المحرك تلقائي).
7. **فصل كامل**: ملفات ومفاتيح وبرومبتات وحالة لكل محرك، التسجيل في EngineList بس، بوابة CI خضرا، ومفيش رجوع صامت لمحرك تاني ولا sherpa-onnx.
8. شاشة «هتترجم إزاي؟» فيها صف اختيار المحرك، والوضع البصري/الهجين بيختفي لو المحرك مش بياخد صورة.
9. إصلاح: قسم اللهجات في لوحة المحرك ماكانش بيظهر من v1519؛ وزرار «ترجم» كان ممكن يشغّل محرك قديم بعد تبديل المحرك — دلوقتي الجلسة بتتبني من جديد.

⚠ ما اتجرّبش على جهاز — اللي اتأكد: فحص الكود + بوابة الفصل + اختبارات CI. محتاج تجربة على جهازك: تحميل الموديلات، كل محرك من زرار «ترجم»، وويسبر على arm64.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1532.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/proguard-rules.pro
➕ أضاف:  app/src/main/cpp/CMakeLists.txt
➕ أضاف:  app/src/main/cpp/jni.cpp
➕ أضاف:  app/src/main/cpp/stub.cpp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGroqApi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngGroqPlug.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngMoon.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngWhisper.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineList.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/GFreeTr.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/ModelDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlugKit.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/SimpleEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Store.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1531-run340` (للرجوع: Actions ← Rollback)
