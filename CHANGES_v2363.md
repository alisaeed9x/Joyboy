# Joyboy v2363 — التالي والسابق لأغاني الموبايل على التلفزيون (فوق v2362)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- أغنية من الموبايل على التلفزيون: التالي كان بيقول «مفيش أغنية تالية» والسابق بيرجّع لأولها بس → بقوا يقلّبوا في القايمة.
- لما تبعت أغنية من صفحة غير صفحة الموسيقى، القايمة ماكانتش بتروح → بقت تروح.

## ⚠️ خد بالك
- حدّث الموبايل والتلفزيون الاتنين.

<details><summary>التفاصيل التقنية</summary>
MusicService.isYtStream (بتستثني CastCache.isCast) · TvQueue.playCur.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2363.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaOps.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
➕ أضاف:  dev-tests/kea/props.py
➕ أضاف:  dev-tests/kea/run.txt
➕ أضاف:  dev-tests/kea/run_kea.sh
✏️ عدّل:   dev-tests/logic/push.sh
✏️ عدّل:   dev-tests/logic/run.sh
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2362-run775` (للرجوع: Actions ← Rollback)
