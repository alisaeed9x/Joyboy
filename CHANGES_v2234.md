# Joyboy v2234 — أصوات جديدة وميكس بين المحركات (فوق v2233)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- أصوات Piper: كريم (راجل) وMiro (راجل) وDii (ست)، كل واحد حوالي ٦٣ ميجا.
- أصوات nipponjo: راجلين وستّين في تنزيل واحد حوالي ٧٣ ميجا.
- «ميكس أصوات»: من إعدادات الدبلجة ← الصوت، تختار أصوات من Voca وKemeTone وPiper وnipponjo مع بعض.
- كل متكلم بياخد صوت من نوعه وبيفضل محتفظ بيه مع الفيديو، وتقدر تغيّره بإيدك من «الشخصيات».

## ⚠️ خد بالك
- أصوات Miro وDii وnipponjo للاستخدام غير التجاري بس.
- أصوات Piper بتنطق بقارئ النطق بتاع التطبيق، فممكن تختلف عن العينات اللي على النت. اسمعها على جهازك.
- لو غيّرت المحرك أو تركيبة الميكس، المتكلم اللي صوته مش في التركيبة بياخد صوت جديد من نفس النوع.

<details><summary>التفاصيل التقنية</summary>
DubVoices.kt (جديد: الكتالوج وDubPoolTts) · DubPhonAr.kt · ortbridge.cpp (NjLib بدل FpLib، وTvLib.nPiper) · Dubber · DubSet (dub_pool) · DubUi · DubTts · MySetups · ModelReport · TrLaneUi.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2234.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/ortbridge.cpp
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubPhonAr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubVoices.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelReport.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MySetups.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2233-run677` (للرجوع: Actions ← Rollback)
