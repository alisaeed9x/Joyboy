# Joyboy v2270 — محرك تليجرام لتفريغ الكلام (فوق v2269)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- محرك «✈️ تليجرام» في قايمة المحركات بعد جيميناي وجروك: بيكتب كلام الفيديو على الجهاز نفسه من غير مفاتيح.
- لغاته بتتنزّل من مركز الموديلات في قسم «تليجرام»، كل حزمة حوالي 30 لـ40 ميجا.
- أول مرة تشغّله هيسألك تنزّل اللي ناقص. مفيش حاجة بتتنزّل في الأول من نفسها.
- لغة الفيديو: تلقائي، أو تختارها بإيدك.
- المحرك بيفرّغ بس، والترجمة بالمترجم اللي تختاره. لو عندك مفتاح ترجمة بيتختار أول مرة لوحده، وتقدر تغيّره أو تخليها «تفريغ بس».

## ⚠️ خد بالك
- جرّبه على فيديو عربي مصري وفيديو إنجليزي، وقولي الدقة والسرعة.

<details><summary>التفاصيل التقنية</summary>
EngTelegram.kt · cpp/tabridge.cpp · CMakeLists · EngineList · ModelReport · workflow tinyasr-lib.yml (بيبني libtinyasr.so على release plugins-v1).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2270.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/CMakeLists.txt
➕ أضاف:  app/src/main/cpp/tabridge.cpp
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngTelegram.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineList.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelReport.kt
✏️ عدّل:   dev-tests/panic_registry.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2269-run713` (للرجوع: Actions ← Rollback)
