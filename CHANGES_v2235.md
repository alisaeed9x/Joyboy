# Joyboy v2235 — طبقة الصوت زي الأصل، وتلبيس صوت الممثل (فوق v2234)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- طبقة صوت الدبلجة بقت تقرّب من طبقة المتكلم الأصلي، ولما يبقى فيه أكتر من صوت فاضي بيتختار الأقرب (مفعّلة، وتتقفل من إعدادات الدبلجة ← الصوت).
- «تلبيس صوت الأصل» (تجريبي، مقفول): بيقرّب لون صوت الدبلجة من صوت الممثل. تنزيل حوالي ٤١ ميجا.

## ⚠️ خد بالك
- الاتنين محتاجين «تحديد المتكلمين» شغّال.
- التلبيس بيبطّأ تجهيز الجمل، وجودته أحسن مع «فصل حقيقي» عشان العيّنة تبقى من غير موسيقى.

<details><summary>التفاصيل التقنية</summary>
DubMorph.kt (جديد) · ortbridge.cpp (ToneLib) · DubDiar (pitchOf/refOf) · Dubber · DubSet · DubUi · DubTts.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2235.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/ortbridge.cpp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubDiar.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubMorph.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2234-run678` (للرجوع: Actions ← Rollback)
