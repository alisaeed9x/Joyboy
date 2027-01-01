# Joyboy v2068 — تشخيص «تعرّف النظام» (فوق v2067)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- «تعرّف النظام» كان بيرجّع صفر جمل (كود 7 = مفيش تطابق) من غير ما نعرف السبب. دلوقتي بيسجّل في اللوج سطر 🔎 تشخيص بعد كل مقطع: الخدمة سمعت كلام ولا لأ، ومستوى الصوت اللي اتبعتلها، وأعلى مستوى سمعته.
- لو الخدمة رجّعت نص جزئي من غير نتيجة نهائية، بقى بيتاخد بدل ما يضيع.

## ⚠️ خد بالك
- ابعت اللوج تاني بعد مقطع واحد وهنعرف هل المشكلة في الصوت اللي بيوصل للخدمة ولا في صعوبة الكلام (أنمي بموسيقى وجلبة).

<details><summary>التفاصيل التقنية</summary>
SysAsr.Piece فيه feed/began/rms/partial/ms. Seq بيسجّل onBeginningOfSpeech وonRmsChanged وonPartialResults وبيطلب EXTRA_PARTIAL_RESULTS. SysAsr.diag بيطلّع السطر، والمحرك وتقرير التجربة بيعرضوه. من غير ملفات kt جديدة.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2068.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngSysAsr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SysAsr.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2067-run508` (للرجوع: Actions ← Rollback)
