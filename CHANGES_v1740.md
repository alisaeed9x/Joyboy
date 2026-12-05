# Joyboy v1740 — إصلاح: التلفزيون + بصري + جروك (فوق v1739)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- بعد v1739 (جروك بقى متاح على التلفزيون): لو المحرك جروك والمصدر بصري، البصري كان هيفشل لأن جروك مابيقراش صور. دلوقتي قبل أي بدء على التلفزيون لو المصدر بصري والمحرك مابيقراش صور، بيتحوّل لمحرك بيقرا صور (جيميناي) من غير ما تعمل حاجة، وبيتسجّل في اللوج.

## ⚠️ خد بالك
- الصوتي على التلفزيون بجروك مابيتأثرش.

<details><summary>التفاصيل التقنية</summary>

- `TrPure.tvVisionSwitch(isTv, remote, visualPlan, engineImageIn)` (قرار نقي) + صفوفه في `TrPureTable`.
- `Player.tvEngineGuard()` بقى بيحوّل لو المحرك مش tvOk **أو** (المصدر بصري والمحرك مافيهوش imageIn).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1740.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrPure.kt
✏️ عدّل:   app/src/test/java/devtests/trpuretest/TrPureTable.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1739-run400` (للرجوع: Actions ← Rollback)
