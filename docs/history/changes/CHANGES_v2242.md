# Joyboy v2242 — الدبلجة ما تلفّش وما تسكتش (فوق v2241)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- مع Piper أو «ميكس أصوات» لو مفيش صوت من نوع المتكلم: الصوت كان بيفضل يتبدّل والجمل تتعاد للأبد → بقى بيثبت على أقرب صوت متنزّل.
- الجملة اللي صوتها فشل (قطع نت مثلًا) كانت بتفضل ساكتة → بتتحاول تاني ٣ مرات.
- لما الدبلجة تتحوّل للصوت الاحتياطي كانت بتفضل عليه → بتجرّب ترجع للأساسي بعد دقيقتين.
- لو مفيش أي صوت شغال، الزرار كان بيفضل «وقّف الدبلجة» ومفيش حاجة بتحصل → الدبلجة بتقفل لوحدها.

<details><summary>التفاصيل التقنية</summary>
Dubber.loadSpeakers (allowed) · reviveFailed · tryPrimary · giveUp/onSelfStop · Player.kt.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2242.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2241-run685` (للرجوع: Actions ← Rollback)
