# Joyboy v2118 — المحتوى المحمي، الباتش الأول: كشف بالاسم والدومين + إخفاء (فوق v2117)

> **ما اتعملش compile ولا اتجرّب على جهاز.** الخطة كاملة: `JOYBOY_PROTECTED_CONTENT_PLAN.md`.

## ✨ جديد
- أي فيديو اسمه أو دومين صفحته أو دومين رابطه (HLS/MP4) مخالف بيتخفى من: آخر المشاهدات وسجل المشاهدة والمكتبة (الرف) ومكتبة الترجمات وسجل اللوجات. أي إشارة منهم تكفي.
- الكشف بيتحسب وقت العرض (مفيش علامة متخزّنة)، فمفيش أثر بيتمسح بالأحمر.
- إعداد جديد «🔒 إخفاء المحتوى المحمي» (افتراضي شغّال).

## ⚠️ لسه ما اتعملش (باتشات جاية)
- القوايم هنا «بذرة» صغيرة (حوالي 40 دومين وشوية كلمات). قوايم UT1 وLDNOOBW الكاملة بتتنزّل من مركز الموديلات في باتش جاي.
- موديل الصور، والبلور بدل الإخفاء، وطلب الرقم السري (النمباد) عند الفتح: لسه. دلوقتي المحمي **مخفي بس ومفيش طريق لفتحه** غير إنك تقفل الإعداد.
- نقل الفيديوهات المحلية المخالفة للفولدر الآمن تلقائيًا: لسه.
- مكتبة الفيديوهات المحلية نفسها (من الميديا ستور) مش مغطّاة، المغطّى آخر المشغّلة والمشاهدة والترجمات واللوجات.
- زرار يدوي «مش محمي / احميه»: لسه.

<details><summary>التفاصيل التقنية</summary>

- `Protected.kt` جديد: `normalize/domainHit/textHit/check/hide`. الكلمات بتتطابق كاملة (token) عشان analysis ≠ anal.
- `Recents.loadAll/merged`, `TrLib.items`, `LogArchive.list`: فلتر `Protected.hide`.
- `Settings.kt`: صف `prot_on`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2118.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchive.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/Protected.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Recents.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLib.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2117-run559` (للرجوع: Actions ← Rollback)
