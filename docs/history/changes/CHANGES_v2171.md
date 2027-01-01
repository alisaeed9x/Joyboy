# Joyboy v2171 — مدبلجين جداد: Supertonic 3 وFastPitch، والتبديل بدوسة (فوق v2170)

> **ما اتعملش build للتطبيق ولا اتجرّب على جهاز.**

## ✨ جديد
- من إعدادات الدبلجة: قايمة «المدبلج» فيها Supertonic 3 وFastPitch وTiny-Voca وMicro-Voca وNano-Voca وجيميناي وMMS وصوت الموبايل. دوسة واحدة تبدّل.
- التبديل بيتطبّق حتى والدبلجة شغالة، والجمل اللي اتولّدت قبل كده بنفس الصوت بترجع من المحفوظ.
- Supertonic 3: عربي، ١٠ أصوات رجالي وحريمي.
- FastPitch: عربي، ٤ أصوات.

## ⚠️ خد بالك
- أول مرة اختار المدبلج ودوس «نزّل»: Supertonic حوالي ١٤٥ ميجا، وFastPitch حوالي ٢٤٥ ميجا، غير مكتبات التشغيل لو مش موجودة.
- الاتنين تقال، فأول جملة ممكن تتأخر على موبايل ضعيف.
- ترتيب أصوات FastPitch (رجالي/حريمي) متخمّن، اسمعه وقولّي لو معكوس.
- محوّل نطق FastPitch ترخيصه غير تجاري.

<details><summary>التفاصيل التقنية</summary>

- DubEngines.kt (SupertonicTts · FastPitchTts) + DubPhon.kt (نقل محوّل النطق، مطابق للأصل على ١٥٧٨ سطر).
- svbridge.cpp: StLib (sherpa GenerateWithConfig) وFpLib (ONNX Runtime: fp_ms + hifigan).
- Dubber.switchVoice للتبديل الحي.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2171.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/svbridge.cpp
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubEngines.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubPhon.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2170-run613` (للرجوع: Actions ← Rollback)
