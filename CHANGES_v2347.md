# Joyboy v2347 — إصلاح الشاشة الفاضية في موسيقى التلفزيون (فوق v2346)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- أغنية مبعوتة للتلفزيون كانت ممكن تفتح على شاشة فاضية → بقت تفتح على مشغّل الموسيقى.

## ⚠️ خد بالك
- حدّث التلفزيون نفسه، وجرّب تبعت أغنية من الموبايل والبرنامج مقفول على التلفزيون.

<details><summary>التفاصيل التقنية</summary>
Main.kt showTabFn: ensureMusic قبل حساب prevView/target، وvis مايتخطاش prevView لو التبويب نفسه.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2347.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2346-run765` (للرجوع: Actions ← Rollback)
