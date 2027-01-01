# Joyboy v1731 — المرحلة 2b: اختيار المحرك من مكان واحد (TrState.setEngine) · فوق v1730

> **ما اتعملش compile ولا اتجرّب على جهاز.** v1730 بيلده وقع في فحص «فصل جيميناي» (تعليق في TrPure ذكر اسم ملف المحرك) — اتصلّح هنا.

## 🐞 اتصلح
- بيلد v1730 كان واقع في خطوة «Unplug Gemini» بسبب تعليق بيذكر اسم ملف المحرك جوه `TrPure.kt`. اتشال.
- اختيار المحرك من الريموت («eng») ومن صف «المحرك الافتراضي» كان بيسيب ذاكرة المحرك الصوتي القديمة، فالمحرك اللي اخترته ممكن يتبدّل لوحده لما تقلب بين صوتي وبصري. دلوقتي أي اختيار صريح بيمسحها.
- لما تفتح تاب البصري والمحرك الصوتي بتاعك بيتبدّل لمحرك بيدعم الاتنين، الذاكرة كانت بتتمسح فورًا وماكانش بيرجع محركك لما ترجع صوتي. دلوقتي تبديل القسم مابيمسحش الذاكرة، فمحركك بيرجع.

## ✨ جديد
- `TrState.setEngine(id, origin)`: الكاتب الوحيد لاختيار المحرك. بيحدّد مين طلب (مستخدم/ريموت/افتراضيات = صريح، والقسم/حارس التلفزيون/الاستعادة = مش صريح) وبيتصرف على كده.
- اختبارات CI لقرارات ذاكرة المحرك الصوتي.

## 🗑️ اتشال
- مفتاح `mt_tr_mode` ما بقاش بيتكتب (كان بيتكتب ٨ مرات ومفيش حد بيقراه).

## ⚠️ خد بالك
- جرّب: اختار محرك صوتي، افتح تاب البصري، ارجع للصوتي — المفروض يرجع محركك.
- مفيش تغيير في توقيت بناء الجلسة (لسه المشغّل هو اللي بيزامن الجلسة بعد التبديل).

<details><summary>التفاصيل التقنية</summary>

- `TrState`: `Origin` (USER/REMOTE/DEFAULTS صريحة · SECTION/GUARD/RESTORE لأ) · `setEngine` · `isAudioEngine` · `rememberAudioEngine` · `takeSavedAudioEngine` · `setVisualEngine`/`clearVisualEngine` (الكاتب الوحيد لـ`tr_audio_engine_id` و`visual_engine_id`).
- `TrPure`: `shouldRememberAudio` · `audioEngineToRestore` · `clearsAudioMemory` + إصلاح التعليق.
- `Player`: `selectEng`/`selectEngine` (دول بقوا يقبلوا origin) · صف المحرك الافتراضي · الريموت `eng` · `tvEngineGuard` · `engineStart`/`engineTranscribeStart` · `trSectionEnforce` · اختيار أوفلاين · محرك بصري صريح.
- `TrProfile.restore` و`TrWizard` (اختيار المحرك + استعادته عند القفل من غير حفظ) بقوا ينادوا `TrState.setEngine`.
- `TrPureTable`: صفوف D3.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1731.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrProfile.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrPure.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrState.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/test/java/devtests/trpuretest/TrPureTable.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1730-run395` (للرجوع: Actions ← Rollback)
