# Joyboy v1951 — تشغيل فيديو المتصفح بنفس محرّك شبكة المتصفح (فوق v1950)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- فيديو HLS اللي جاي من المتصفح كان لسه بيتجلب بالطريقة القديمة، رغم إن v1949 قال إنه اتغيّر. دلوقتي بيتجلب بنفس طريقة المتصفح.

<details><summary>التفاصيل التقنية</summary>
Player.buildPlayer كان بيبني المصدر من DefaultHttpDataSource من غير المرور على cachedDsf. الاختيار بقى في netBase.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1951.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1950-run461` (للرجوع: Actions ← Rollback)
