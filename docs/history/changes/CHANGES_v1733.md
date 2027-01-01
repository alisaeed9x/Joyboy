# Joyboy v1733 — المرحلتين 2d + 2e: النوع (تفريغ/ترجمة) واللهجة من مكان واحد · فوق v1732

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **«ترجم بـ…» كان بيفرّغ بدل ما يترجم** لو كنت مختار «تفريغ بس» قبلها. دلوقتي لما تدوس «ترجم بـ…» (من الشيت أو من الريموت أو من بريست السرعة) بتترجم فعلًا، والنوع المحفوظ بيتحوّل لـ«ترجمة» عشان الشاشة تقول اللي بيشتغل بالظبط. ولو دوست «تفريغ بس» بيفرّغ زي ما هو.
- اللهجة اللي بتتغيّر من إعدادات التلفزيون (سوفت صب) كانت بتغيّر مفتاح واحد من اتنين، فلو اخترت «فصحى» كانت ممكن تفضل لهجة قديمة شغّالة. دلوقتي الاتنين بيتكتبوا مع بعض.

## ✨ جديد
- `TrState` بقى المالك الوحيد لـ: النوع (تفريغ/ترجمة)، ونسخته في الخطة المحفوظة، ومفتاحَي اللهجة. أي شاشة (الريموت، البريستات، الويزرد، استعادة البروفايل، شاشة الافتراضيات، شاشة الإعدادات) بتنادي نفس الدوال.
- اختبارات CI جديدة لقرارات النوع واللهجة.

## 🗑️ اتشال
- نسخ مكررة بتكتب `tr_kind` و`tr_s_only` و`lang` و`conv_dialect` بإيدها في ٨ أماكن، وسطور تحديث لهجة المحرك المنسوخة ٥ مرات في المشغّل.
- حالة «عيب معروف» D-TX من جدول الاختبارات (اتنقلت لحالة عادية).

## ⚠️ خد بالك
- **تغيير سلوك مقصود:** «ترجم بـ…» بيكتب النوع «ترجمة» (كان بيسيب «تفريغ» محفوظ). لو كنت متعوّد على العكس قولّي.
- جرّب: اختار «تفريغ بس»، بعدين دوس «ترجم بـ…» — المفروض يترجم. وجرّب «تفريغ بس» تاني.
- جرّب لهجة من الإعدادات ثم «فصحى» من التلفزيون، وتأكد إن اللهجة رجعت فصحى.

<details><summary>التفاصيل التقنية</summary>

- `TrPure`: `normKind` · `kindForExplicitStart` · `transOnlyAfterExplicitStart` · `normDialect` (وشيل `transOnlyAfterTranslateChain`).
- `TrState`: `kind()` · `tx()` · `setKind()` (بيكتب `tr_kind` وبيزامن `tr_s_only` عن طريق `TrWizard.syncSaved`) · `setSavedOnly()` (الكاتب الوحيد لـ`tr_s_only`) · `applyToRuntime()` · `writeDialect()` (الكاتب الوحيد لـ`lang`+`conv_dialect`، فصحى ← `conv_dialect` فاضي).
- `TrProfile`: `kind()` بيفوّض لـ`TrState` · `setMode` و`restore` (`tr_kind`) و`applyDialect` بيستخدموا الكتّاب الجداد.
- `TrWizard`: `apply` و`save` و`syncSaved` بيستخدموا `writeDialect`/`setSavedOnly`. `TrPresets.apply`: `tr_src` عن طريق `TrState.setSource`. `Main`: صف اللهجة بيستخدم `TrProfile.applyDialect`.
- `Player`: `trIsTx` · `syncTxFlag` · `hardSubStart` · `engineStart` (للصوتي: `setKind(translate)` قبل الخطة، و`only=false`) · `engineTranscribeStart` · سوفت صب `sfgo` · ٥ مواضع `engSync()` بدل السطر المنسوخ.
- `TrPureTable`: صفوف D-TX عادية + `normKind` + `normDialect`.
- مفيش هجرة جديدة: أسماء المفاتيح المحفوظة ما اتغيّرتش.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1733.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Presets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrProfile.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrPure.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrState.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/test/java/devtests/trpuretest/TrPureTable.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1732-run397` (للرجوع: Actions ← Rollback)
