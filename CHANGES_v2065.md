# Joyboy v2065 — رجوع عن v2064 (فوق v2064)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🗑️ اتشال
- زرار «🎧 ابعت جزء من الصوت لـ Gemini (من مكاني)» اتشال من قايمة المشغّل وقايمة التلفزيون، لأنه ماعملش المطلوب (كان بينزّل المقطع الأول وبعدين يرفعه).
- باتش الصوت القديم وباقي الأزرار زي ما كانت قبل v2064.

<details><summary>التفاصيل التقنية</summary>
رجوع GhAudio.kt وPlayer.kt لحالتهم في v2063 (شيل GhAudio.sendPart وFullAudio.extractRange وPlayer.sendAudioPart). من غير ملفات kt جديدة.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2065.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/GhAudio.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2064-run505` (للرجوع: Actions ← Rollback)
