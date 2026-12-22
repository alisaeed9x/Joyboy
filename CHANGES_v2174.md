# Joyboy v2174 — دبلجة من غير نت: تشكيل وترجمة على الموبايل (فوق v2173)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- في إعدادات الدبلجة: «دبلجة من غير نت». بتترجم بـML Kit وتشكّل على الموبايل.
- «التشكيل على الجهاز» بقى اختيار لوحده حتى وانت أونلاين. موديله ٥ ميجا وبتنزّله من نفس الشاشة.
- من غير نت ولو صوت جيميناي هو المختار، بيتستخدم صوت على الموبايل بداله.

## ⚠️ خد بالك
- قبل ما تقفل النت نزّل: مكتبات التشغيل، وموديل التشكيل، وصوت على الجهاز، وحزمة العربي وحزمة لغة الفيديو في ML Kit، ومحرك سينس فويس.
- للتفريغ من غير نت: اختار سينس فويس كمحرك ترجمة، شغّل الترجمة، وبعدين الدبلجة.
- ترجمة ML Kit فصحى بس وأضعف من جيميناي.
- ML Kit بيعرف لغة الأصل من شكل الحروف: أي لغة بحروف لاتيني هيعتبرها إنجليزي.

<details><summary>التفاصيل التقنية</summary>

- DubOffline.kt: TkLib · DubTkModel (libtashkeel MIT، commit 9b91c2d) · TkText · LocalTashkeel · MlKitDubTrans.
- ortbridge.cpp: TkLib.nRun. DubSet: offline()/tashkeelNow()/redoTr() و TASHK_LOCAL.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2174.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/ortbridge.cpp
➕ أضاف:  app/src/main/java/com/tttt/subtitler/DubOffline.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubTts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Dubber.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2173-run616` (للرجوع: Actions ← Rollback)
