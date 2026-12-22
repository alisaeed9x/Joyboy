# Joyboy v2173 — إصلاح تجهيز النسخة (فوق v2172)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- النسخ الأخيرة ماكانتش بتنزل عندك؛ سبب الوقوف اتشال، والنسخة دي فيها كل جديد الدبلجة.

<details><summary>التفاصيل التقنية</summary>

- karaoke_test: svbridge.cpp عدّى 60 ألف بايت. جلسات ONNX المباشرة (TvLib/FpLib) اتنقلت لـ ortbridge.cpp في نفس المكتبة (CMakeLists).
- بوابة فصل المحركات: DubTts كان بينده على جيميناي بالاسم ← EnginePlug.dubSpeechKeys().
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2173.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/cpp/CMakeLists.txt
➕ أضاف:  app/src/main/cpp/ortbridge.cpp
✏️ عدّل:   app/src/main/cpp/svbridge.cpp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2172-run615` (للرجوع: Actions ← Rollback)
