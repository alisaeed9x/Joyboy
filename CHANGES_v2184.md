# Joyboy v2184 — الأحمر يمسح الجلسة دي بس، والاسترجاع يرجّع الصفحات (فوق v2183)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الأحمر كان بيمسح جلسات قديمة → بقى يمسح من آخر مرة دخلت فيها بس. الجلسة الجديدة بتبدأ لما تقفل التطبيق، أو تسيبه أكتر من دقيقة.
- كان بيقفل كل التابات → بقى يقفل تابات الجلسة دي والتاب اللي قدّامك.
- استرجاع الجلسة ما كانش بيرجّع الصفحات والبحث → النسخة بقت بتتاخد قبل أي مسح.

## ⚠️ خد بالك
- اقتراحات البحث اللي جوه صفحة جوجل نفسها بتتمسح كلها، القديم والجديد.
- جرّب: ابحث، اقفل التطبيق، افتحه وابحث تاني، دوس الأحمر، وبعدين استرجع.

<details><summary>التفاصيل التقنية</summary>
JoyApp.trackSession، JoyHost (newSession/loadSessionAnchor/browserActivity)، MainActivity.panicSessionNow، PanicVault، ClipHistory.clearSince.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2184.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ClipHistory.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PanicVault.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2183-run626` (للرجوع: Actions ← Rollback)
