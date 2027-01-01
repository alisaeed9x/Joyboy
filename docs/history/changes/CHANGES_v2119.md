# Joyboy v2119 — المحتوى المحمي: الفولدر الآمن + القوايم الكاملة + نقل الفيديوهات المحلية (فوق v2118)

> **ما اتعملش compile ولا اتجرّب على جهاز.** الخطة والمتبقي: `JOYBOY_PROTECTED_CONTENT_PLAN.md`.

## ✨ جديد
- **📂 الفولدر الآمن:** فولدر مخفي جوه التطبيق. بتفتحه بـ5 دوسات سريعة على «المتصفح» ← الرقم السري (نفس النمباد). لو فيه جلسة محفوظة للأحمر بيسألك: فولدر آمن ولا استرجاع الجلسة.
- **نقل أوتوماتيك:** أي فيديو محلي اسمه مخالف بيتنقل للفولدر الآمن وقت فحص المكتبة ويختفي من المكتبة. محتاج إذن «كل الملفات». من غير الإذن بيتخبّى من المكتبة بس ومابيتنقلش.
- جوه الفولدر الآمن: تشغيل · «رجّعه مكانه» · مسح للفيديوهات المنقولة، وقايمة بالمحمي من آخر المشاهدات والسجل (افتح · «مش محمي»).
- **زرار يدوي:** «🔒 احميه» لأي فيديو من آخر المشاهدات، و«✅ مش محمي» لأي محمي غلط. القرار اليدوي أقوى من الكشف التلقائي ومابيتلغيش.
- **مركز الموديلات ← قسم «🔒 الحماية»:** قوايم كلمات (عربي + إنجليزي) وقايمة مواقع الكبار الكبيرة (حوالي 4.6 مليون دومين). بتتنزّل بإيدك، وبتزوّد البذرة الصغيرة اللي في التطبيق.
- إعداد جديد «📂 نقل الفيديوهات المحلية المخالفة للفولدر الآمن تلقائيًا» (افتراضي شغّال).

## ⚠️ خد بالك
- كلمات القايمة الكبيرة «ضعيفة»: لازم اتنين مختلفين في نفس الاسم (عشان مثلًا «Sex Education» ما تتخبّاش). الكلمات القوية بالبذرة كفاية لوحدها زي الأول.
- القايمة الكبيرة بتتحوّل لفهرس على الجهاز مرة واحدة بعد التنزيل (ممكن ياخد شوية ثواني). ما اتأكدتش من حجم التنزيل بالظبط (قدّرته حوالي 20 ميجا).
- النقل بينسخ الفيديو الأول وبعدين يمسح الأصل. لو المساحة مش كفاية أو الأصل ما اتمسحش، النقل بيتلغي والفيديو بيفضل مكانه (متخبّي من المكتبة بس).
- الزرار الأحمر **مابيمسحش** الفولدر الآمن (دي ملفاتك مش أثر جلسة). المحمي في آخر المشاهدات والسجل لسه بيتمسح بالأحمر زي أي أثر.
- لسه ما اتعملش: موديل الصور · البلور بدل الإخفاء · طلب الرقم عند الضغط على المحمي من الشاشات (المحمي بيتخبّى وبتفتحه من الفولدر الآمن) · تغطية المكتبة المحلية بالكامل غير بالاسم.

<details><summary>التفاصيل التقنية</summary>

- جديد: `SafeFolder.kt` (فولدر `filesDir/.sf` + `sf_meta.json`، نقل بنسخ/تحقق/مسح، `restore` بيعلّم `f:<name>:<size>` «مش محمي»)، `SafeFolderUi.kt`، `ProtLists.kt` (إدخالات المركز `prot-ldnoobw` و`prot-ut1`، فهرس FNV-1a 64-بت مرتّب `adult.idx` بـmemory-map وبحث ثنائي).
- `Protected.kt`: قرار يدوي بهاشات SHA-256 في `prot_manual` (مفاتيح: id/uri/url)، `check/hide(+id)`، `filterLocal`، مسار فيه `/.sf/` = محمي، كلمات ضعيفة `ProtLists.weakHits >= 2`.
- `VideoScan.scan` ← `Protected.filterLocal`. `VaultHold.openPin` ← `SafeFolderUi.afterPin`. `Core.kt`: `Protected.attach` + `ProtLists.attach`. `Settings.kt`: `prot_move`. `TrLib`/`LogArchive`: بيمرّروا الـid للقرار اليدوي.
- الأحمر (docs/PANIC_RULES.md): `sf_meta.json` · `ldn_*.txt` · `prot_manual` متسجّلين NOT_VIDEO في `panic_registry.txt` بسبب مكتوب.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   AI_GUIDE.md
➕ أضاف:  CHANGES_v2119.md
➕ أضاف:  JOYBOY_PROTECTED_CONTENT_PLAN.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchive.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/ProtLists.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Protected.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/SafeFolder.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/SafeFolderUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLib.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VaultHold.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VideoScan.kt
✏️ عدّل:   dev-tests/panic_registry.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2118-run560` (للرجوع: Actions ← Rollback)
