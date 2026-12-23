# Joyboy v2194 — إصلاحات الدبلجة ومشاعر ونوع من الصوت (فوق v2193)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الفيديو المتدبلج قبل كده كان ممكن يتسرّع مرتين → السرعة بقت بتتحفظ.
- مع فصل الصوت كان الأصل مكتوم طول الوقت → بقى بيتكتم وقت الجمل المدبلجة بس.
- أول جمل كانت ممكن تاخد صوت غلط → التعرّف على المتكلمين مابقاش يستنى الفصل.
- الفصل كان بيتعاد كل مرة → بقى بيتحفظ.
- سطر ناقص في التشكيل كان بيضيّع تشكيل ١٦ جملة → بقى بيأثر على نفسه بس.

## ✨ جديد
- فصل الصوت للفيديو الأونلاين ولحد ٤٠ دقيقة.
- صوت جيميناي بيجهّز جمل أبعد (٤ دقايق قدّام).
- لو الممثل زعق أو همس، الدبلجة بتعلى أو توطى معاه.
- راجل ولا ست بيتحدد من الصوت نفسه لما يكون واضح.

## ⚠️ خد بالك
- فصل حلقة طويلة بياخد وقت ونت وحوالي ٥٠٠ ميجا. بعض روابط البث مش هينفع معاها وهترجع لخفض الصوت.
- المشاعر والنوع محتاجين «اعرف كل شخص من صوته»، وبيشتغلوا على الفيديوهات اللي لسه ما اتحللتش.
- أصوات الأنمي ممكن تلخبط النوع (ولد بصوت ست). غيّر الصوت من «الشخصيات».

<details><summary>التفاصيل التقنية</summary>
Dubber (savedRate، step، startSeparation)، DubSep (على أجزاء)، KaraokeTool.decodeStereo، DubDiar (loudness، genderOf)، DubTrans (تشكيل مرقّم)، DubUi.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2194.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubDiar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSep.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTrans.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KaraokeTool.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2193-run637` (للرجوع: Actions ← Rollback)
