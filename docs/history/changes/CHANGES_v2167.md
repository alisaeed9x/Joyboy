# Joyboy v2167 — أصوات دبلجة بديلة + الدبلجة بتتحفظ مع الفيديو (فوق v2166)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- من أدوات الدبلجة ← «الصوت الحالي» تقدر تختار: Tiny-Voca أو Micro-Voca أو Nano-Voca أو صوت الموبايل.
- الجملة اللي اتدبلجت بتتحفظ مع الفيديو: تفتحه تاني وتدوس «دبلج» تشتغل من المحفوظ من غير ما تتولّد من الأول، حتى بعد تحديث التطبيق.

## ⚠️ خد بالك
- Micro وNano لازم يتنزّلوا الأول من نفس الشاشة.
- الدبلجة اللي اتعملت قبل النسخة دي هتتولّد مرة واحدة من جديد.
- مسح بيانات التطبيق أو زرار الطوارئ بيمسحوها.

<details><summary>التفاصيل التقنية</summary>

- DubModels.VARIANTS + TinyVocaTts(id). من غير SHA-256 لملفات Micro/Nano.
- Dubber: index.json في filesDir/dub/<هاش vid>؛ openTts بقى وقت التوليد بس.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2167.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2166-run609` (للرجوع: Actions ← Rollback)
