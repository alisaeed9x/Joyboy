# Joyboy v2204 — اللوج بيقولك أنهي موديل شغّال (فوق v2203)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- أول ما تبدأ ترجمة أو دبلجة: اللوج بيكتب كل موديل منزّل، وقدامه «✅ شغّال» أو «➖ مش مستخدم» والسبب.
- لو ميزة متفعّلة وموديلها مش منزّل، هتلاقي سطر تحذير.
- أثناء التشغيل: لو التنقية أو تقسيم المتكلمين ما اشتغلوش، اللوج هيقول.
- لما توقف الدبلجة: ملخص بعدد الجمل اللي اتحدد متكلمها ببصمة الصوت، وحالة فصل الصوت.

## ⚠️ خد بالك
- «✅ شغّال» في أول اللوج معناها إنه هيتطلب في التشغيلة دي. التأكيد إنه اشتغل فعلاً هو سطور التشغيل اللي بعدها.

<details><summary>التفاصيل التقنية</summary>
ModelReport.kt (جديد) · SimpleEngine / EngGemEngine / Dubber (ربط) · ToolBox (halfiltOn + سطور الفشل).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2204.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/ModelReport.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SimpleEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ToolBox.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2203-run647` (للرجوع: Actions ← Rollback)
