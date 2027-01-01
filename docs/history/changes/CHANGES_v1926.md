# Joyboy v1926 — اقتراحات آخر الفيديو على التلفزيون (فوق v1925)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- على التلفزيون، في آخر 15 ثانية من فيديو يوتيوب بيظهر تحت صف فيديوهات (لحد 20). يمين وشمال تتنقل، OK تشغّل، رجوع أو فوق أو تحت يخفيه. بريموت التلفزيون أو ريموت الموبايل.
- لو ما لمستش حاجة، التالي بيشتغل لوحده زي الأول. لو اتنقلت بين الفيديوهات، مفيش حاجة هتشتغل غير اللي تختاره.

<details><summary>التفاصيل التقنية</summary>

- TvUpNext.kt جديد؛ Player.kt: tvUpTick من v469Tick، المفاتيح في dispatchKeyEvent، وv469AutoNext.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1926.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvUpNext.kt
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1925-run436` (للرجوع: Actions ← Rollback)
