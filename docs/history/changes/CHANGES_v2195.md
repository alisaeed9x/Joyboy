# Joyboy v2195 — الجمل المتداخلة في الدبلجة تتقال مع بعض (فوق v2194)

> **ما اتعملش compile ولا اتجرّب على جهاز.** (منطق الترتيب اتجرّب بمحاكاة بس)

## 🐞 اتصلح
- لو اتنين بيتكلموا مع بعض، التاني كان بيستنى الأول يخلص → بقوا يتقالوا مع بعض حسب توقيتهم.
- اتنين بيقولوا نفس الكلمة في نفس اللحظة كانوا بيتحسبوا جملة واحدة → بقوا اتنين.
- جملتين متداخلتين ممكن ياخدوا نفس الصوت → بقى كل واحد بصوته لما الترجمة تعرف إنهم اتنين.
- بعد الإيقاف المؤقت كانت جمل اتقالت بتتعاد → مابقتش.
- FastPitch: شخصيتين كانوا بنفس الصوت بالظبط → بقى فيه فرق طبقة.
- صوت الموبايل: الست كانت ممكن تاخد صوت أغلظ من الراجل → اتظبط.

<details><summary>التفاصيل التقنية</summary>
Dubber (together، buildSegments، resolveSpeaker، step)، DubEngines، DubTts.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2195.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubEngines.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2194-run638` (للرجوع: Actions ← Rollback)
