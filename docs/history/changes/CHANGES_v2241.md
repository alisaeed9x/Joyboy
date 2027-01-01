# Joyboy v2241 — التطبيق بيعرف الراجل من الست بودنه (فوق v2240)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- «🚻 راجل ولا ست» في مركز الموديلات (١٦ ميجا) — بينزل لوحده على الواي فاي مع الدبلجة، وبيحدد نوع كل متكلم من صوته.
- لو الموديل لسه ما نزلش: طبقة الصوت الواضحة جدًا بتحدد النوع.
- عدد الشخصيات بقى على قد الأصوات المتنزّلة (لحد ١٦ مع «ميكس أصوات») بدل ٨.

## ⚠️ خد بالك
- لازم «تحديد المتكلمين» شغال.
- الموديل متدرّب أغلبه على أصوات إنجليزي، فممكن يغلط في لغات آسيوية وأصوات الأطفال والكرتون.

<details><summary>التفاصيل التقنية</summary>
DubGender.kt · TvLib.nGender (ortbridge.cpp) · DubDiar.sureGenderOf · Dubber.resolveSpeaker/loadSpeakers.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2241.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/ortbridge.cpp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubDiar.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubGender.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubMorph.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2240-run684` (للرجوع: Actions ← Rollback)
