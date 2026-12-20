# Joyboy v2121 — بلور المحتوى المحمي + فحص صور فيديوهات الويب + إصلاح كراش استرجاع الجلسة (فوق v2120)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **كراش استرجاع جلسة المتصفح بعد الأحمر:** الاسترجاع كان بيكتب فوق قاعدة بيانات التابات وسجل البحث والتطبيق شغّال وهي مفتوحة، فالمتصفح كان بيقع. دلوقتي الاسترجاع بيتنفّذ في أول لحظة بعد إعادة تشغيل التطبيق، قبل ما أي حاجة تتفتح. (ده السبب الأرجح؛ ما اتأكدش من سجل الكراش نفسه.)
- سجل اللوجات كان بيشوف المحمي بمعرّف مختلف عن باقي الشاشات، فبقى بنفس المعرّف.

## ✨ جديد
- **🌫 بلور المحتوى المحمي:** في آخر المشاهدات ومكتبة الترجمات وسجل اللوجات، المحمي بيظهر مطموس باسم «🔒 محتوى محمي»، وأي فتح أو إعدادات أو قايمة عليه بتطلب الرقم السري الأول. مابيظهرش في البحث. جوه المشغّل مفيش بلور.
- **أندرويد أقدم من 12:** بدل البلور بيظهر موزاييك (مربعات كبيرة) لو الصورة موجودة، ولو مش موجودة بتظهر بلاطة 🔒 من غير صورة.
- إعداد جديد «🌫 المحمي يظهر مطموس…» (شغّال افتراضيًا). لو قفلته المحمي بيتخبّى خالص زي الأول.
- **فحص الصور لفيديوهات الويب:** الموديل بقى يفحص كمان لقطة فيديوهات المتصفح المحفوظة (آخر المشاهدات والفيديوهات المصطادة)، مش المحلي بس. وفيديوهات الويب المصطادة المحمية بقت بتتخبّى من مكتبة الويب.

## ⚠️ خد بالك
- **Falconsai (50 ميجا) ما اتعملش:** مفيش وصول لموقع الموديل من بيئة الشغل، ومحتاج runtime نيتف كمان (ممنوع من غير موافقتك).
- يوتيوب مابيتفحصش بالصورة (لقطته على النت)؛ الاسم والدومين بس.
- لقطة الويب لازم تكون اتحفظت قبل كده (بتتحفظ لما تفتح الفيديو في المشغّل).
- البلور في مكتبة الفيديوهات المحلية والتلفزيون ما اتعملش: المحلي المخالف بيتنقل للفولدر الآمن أو بيتخبّى.

<details><summary>التفاصيل التقنية</summary>

- **المالك:** `PanicVault` (استرجاع الجلسة). `restoreAndRestart` بقى بيكتب علامة `.pv/pending` ويعيد تشغيل العملية؛ `PanicVault.applyPending` بيتنده أول سطر في `JoyApp.onCreate` (العملية الرئيسية بس) وبيعمل `restore` ويكتب مرساة الجلسة بـ`commit`. `SUF` من غير `-shm` والـ`-shm` بيتمسح عند الاسترجاع. اتشال نداء `JoyHost.setSessionAnchor` من مسار الاسترجاع.
- `ProtBlur.kt` (جديد): `masked` · `obscure` (RenderEffect 30f على SDK 31+) · `mosaic` · `gate` (= `VaultPin.open`). `Recents.loadAll(ctx, keepProtected)` · `TrLib.items(c, keepProtected)` · `LogArchive.list(c, keepProtected)`. الواجهات: `AllRail` · `TrLibUi` · `LogArchiveUi`.
- `ProtImage`: `Job.file` + فحص `LinkThumb.fileFor` (آخر المشاهدات الويب غير يوتيوب) و`WebVideos.thumbFile`. `LibraryUi`: فلتر `Protected.hide` على `webList`.
- `Settings.kt`: `prot_blur`. `kt_manifest.txt`: `ProtBlur.kt`.
- الأحمر (docs/PANIC_RULES.md): مفيش أثر جديد (الحكم هاشات في `prot_img` زي ما هو).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   AI_GUIDE.md
➕ أضاف:  CHANGES_v2121.md
✏️ عدّل:   JOYBOY_PROTECTED_CONTENT_PLAN.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AllRail.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchive.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchiveUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PanicVault.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/ProtBlur.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ProtImage.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Recents.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLib.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLibUi.kt
✏️ عدّل:   docs/PANIC_RULES.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2120-run562` (للرجوع: Actions ← Rollback)
