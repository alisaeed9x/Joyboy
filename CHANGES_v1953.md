# Joyboy v1953 — إصلاح تشغيل فيديو HLS · فيديوهات مركز التحميل في مشغّل Joyboy (فوق v1952)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- فيديو HLS كان بيفضل يحمّل من غير ما يبدأ: التطبيق كان بيقص أول حتة من كل قطعة سليمة.
- فيديوهات مركز التحميل بقت تفتح في مشغّل Joyboy.
- الملف اللي بيخلص تحميل المفروض يتفتح في المشغّل.

<details><summary>التفاصيل التقنية</summary>
TsUnwrap.known/open · DownloadsActivity.openFile · JoyHost.playFile.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1953.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TsUnwrap.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsActivity.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1952-run463` (للرجوع: Actions ← Rollback)
