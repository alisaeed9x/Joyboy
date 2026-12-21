# Joyboy v2166 — الدبلجة: جمل ما بتتنطّش، تشكيل، وكارت جوه المشغّل (فوق v2165)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- صوت Tiny-Voca كان بيرمي أجزاء من الجملة عند الفواصل → بقى بينطقها كلها.
- الجمل الطويلة كانت بتترفض → بقت تتقسم وتتلزق.
- جملة بتبدأ قبل ما اللي قبلها تخلص كانت بتدوس عليها → بقت تستناها.
- الدبلجة كانت ممكن تنطق اللغة الأصلية قبل ما الترجمة توصل → بقت تستنى.
- التشكيل بقى جاي من جيميناي نفسه مع الترجمة وقت الدبلجة.

## ✨ جديد
- كارت «🎙 الدبلجة» في نفس شيت الصوت والصورة: دوسة واحدة بتترجم وتدبلج.
- الأداء بيتأثر بالحالة (زعل، غضب، همس، فرحة…) بتغيير السرعة والطبقة والعلو.

## ⚠️ خد بالك
- الترجمة القديمة المحفوظة مفيهاش حالة شعورية — «ترجم من الأول» لو عايزها.
- لو «زرار الترجمة يعمل دبلجة» متفعّل، ضغطة مطوّلة على الزرار بتفتح الشيت.

<details><summary>التفاصيل التقنية</summary>

- DubArabic.splitPhrases: Kotlin Regex.split لا يرجّع مجموعات الالتقاط.
- DubSet.live + DubSet.promptBlock(): برومبت الصوت وترجمة النص (Gemini / Fast / G-Trans).
- TrLaneHost: hasDub/dubStart/dubStop/dubSettings.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2166.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubArabic.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubCore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTrans.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemFast.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGtransApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2165-run608` (للرجوع: Actions ← Rollback)
