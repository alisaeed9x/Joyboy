# Joyboy v2223 — الدبلجة المباشرة بأصوات جيميناي TTS (فوق v2222)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- الدبلجة المباشرة بقت تنطق بصوت جيميناي (صوت راجل واحد ثابت).
- لو حصة الصوت خلصت أو حصل خطأ، بتكمّل بصوت الترجمة المباشرة بدل ما تسكت.

## ⚠️ خد بالك
- التأخير هيزيد (حوالي ١٠ ثواني أو أكتر) لأنه بيجمّع جملة وبعدين ينطقها.
- حصة الصوت المجانية صغيرة وممكن تخلص في دقايق، وهي نفس حصة الدبلجة العادية.
- لو النطق اتأخر كتير عن الفيديو بيعدّي جمل قديمة.
- جرّب: اللهجة، التأخير، التقديم والإيقاف، وإن الصوت ما بيقطعش في نص الكلمة.

<details><summary>التفاصيل التقنية</summary>
DubLive: outputAudioTranscription + flush/speak. GeminiTts.noWait.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2223.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubLive.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2222-run666` (للرجوع: Actions ← Rollback)
