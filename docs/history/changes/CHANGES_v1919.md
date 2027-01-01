# Joyboy v1919 — لوحة الميديا الملتقطة: تشغيل أو تنزيل ثم الجودة

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- لما تفتح لوحة الميديا الملتقطة في المتصفح، أول حاجة بتشوفها زرارين بس: «▶ تشغيل في Joyboy» و«⬇ تنزيل».
- لو الفيديو ليه أكتر من جودة، بتختار الجودة بعد كده (للتشغيل أو للتنزيل). لو جودة واحدة بس، بينفّذ على طول.
- زرار «رجوع» بيرجّعك لاختيار تشغيل/تنزيل.

## ⚠️ خد بالك
- في وضع التشغيل، زرار «تنزيل» جوه قايمة ⋮ بتاعة الصف بيشغّل برضو بدل ما ينزّل. استخدم زرار تنزيل الأول لو عايز تنزّل.

<details><summary>التفاصيل التقنية</summary>

- MediaCaptureDialog.kt: حالة action (play/dl) + chooser قبل LazyColumn؛ playJoy بيستدعي VideoPreviewActivity.startDirect.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1919.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1918-run430` (للرجوع: Actions ← Rollback)
