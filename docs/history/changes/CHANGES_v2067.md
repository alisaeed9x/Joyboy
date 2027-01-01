# Joyboy v2067 — محرك «تعرّف النظام» في إعدادات الوضع الصوتي (فوق v2066)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- محرك جديد اسمه «🎙 تعرّف النظام» بيظهر جنب جيميناي وجروك وسينس فويس وجي ترانس (على أندرويد 13 أو أحدث بس).
- بيفرّغ الكلام بخدمة التعرّف المدمجة في الموبايل: مجاني، من غير مفتاح ولا حساب، ومن غير ما حجم البرنامج يزيد.
- قبل ما يبدأ بيسألك **الفيديو بأي لغة**، لأن الخدمة مابتعرفش اللغة لوحدها. تقدر تثبّت لغة من إعداداته فمايسألش تاني.
- لو موديل اللغة مش منزّل على الجهاز بيسألك تنزّله ولا لأ، وبيتنزّل بس لو وافقت. ولو اللغة متاحة أونلاين بيعرض عليك تكمّل من غير تنزيل.
- الترجمة بتتم بالمترجم اللي مختاره في إعدادات الترجمة.

## ⚠️ خد بالك
- لازم صلاحية الميكروفون (الخدمة بتطلبها حتى لو الصوت من ملف).
- التوقيت تقريبي (حوالي ربع ثانية) لأنه محسوب من فترات الكلام مش من الخدمة.
- مناسب للجمل القصيرة؛ لو الفيديو فيه موسيقى كتير ممكن تطلع جمل ناقصة.
- لو اللغة مش مدعومة على جهازك هتظهر رسالة بدل ما يبدأ.
- الزرار التجريبي «تفريغ 30 ثانية» لسه موجود ودلوقتي بيستخدم اللغة المثبتة (أو العربي).

<details><summary>التفاصيل التقنية</summary>
ملف جديد EngSysAsr.kt (SysAsrPlug + SysAsrEngine على SimpleEngine) وأضيف في kt_manifest وفي EngineList. SysAsr.kt بقى القلب المشترك: check (checkRecognitionSupport) وdownload (triggerModelDownload) وrecognizeBlocking وSeq. بوابة البدء: modelMissing بترجع true لحد ما اللغة تتحدد والموديل يتأكد، وneedModel بتسأل اللغة ثم التنزيل وتكمّل بـKitModelAsk.after. JoyApp.inst جديد للـContext. مفتاح الإعداد e.sysasr.lang. الاستثناء: tvOk=false لأنه onDevice.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2067.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngSysAsr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineList.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SysAsr.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2066-run507` (للرجوع: Actions ← Rollback)
