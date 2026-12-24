# Joyboy v2221 — زرار دبلجة واحد في المشغّل (فوق v2220)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- وقف الترجمة ما كانش بيوقف الدبلجة → بقوا يقفوا مع بعض.
- وضع الدبلجة كان بيفضل متختار في الفيديو اللي بعده → كل فيديو بيبدأ على «ترجمة».

## ✨ جديد
- لما تختار «🎙 دبلجة»، زرار المشغّل اللي جنب الجودة والتحميل بيتكتب عليه «▶ ابدأ الدبلجة» أو «⏹ وقّف الدبلجة».
- ضغطة مطوّلة على نفس الزرار بتفتح الشيت (ومنه ترجع «ترجمة»).

## ⚠️ خد بالك
- لو معلّم «زرار الترجمة يعمل دبلجة» في إعدادات الدبلجة، الزرار هيفضل «ابدأ الدبلجة» في كل الفيديوهات، بس مش هيشتغل لوحده.

<details><summary>التفاصيل التقنية</summary>
Player.kt: dubBtnMode, dubStartNow, dubStopAll, dubNewVideo, cancelTranslate. TrLaneUi.kt: dubOff, dubModeChanged.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2221.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLaneUi.kt
✏️ عدّل:   docs/OPEN.md
✏️ عدّل:   docs/PLAYER_FEATURE_MATRIX.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2220-run664` (للرجوع: Actions ← Rollback)
