# Joyboy v1743 — شيل السوفت صب (الدفعة 1: قطع نقاط الدخول) — فوق v1742

> بطلب علي: السوفت صب وملف الترجمة اللي جنب الفيديو وكل اللي يخصهم بيتشالوا على دفعات. الدفعة دي بتقفل **المداخل** بس.

## 🐞 اتصلح / اتشال
- **زرار «ترجم» مابقاش يفتح شاشتين:** اتشال سؤال «💬 الفيديو فيه سوفت صب» (`softGate`) وشيت اختيار ملف الترجمة من زرار «ترجم» ومن أوامر الريموت (`remoteTrGuarded` بقى بيشغّل على طول).
- **مفيش ترجمة أوتوماتيك للسوفت صب** لما الفيديو يفتح: اتشالوا `autoSub` و`castSubAuto` و`softAuto` وإعادة المحاولة بعد ظهور المسار (`onTracksChanged`).
- **«ابدأ الترجمة» مابقاش بيمسح/يخفي ترجمة السوفت صب** قبل ما يبدأ (`sfClearForBatch` وإخفاء المسار الأصلي).
- إعداد `sf_policy` (اسألني / تلقائي / تجاهل) اتشال من الإعدادات و`TrPure.softAct` واختباراته.

## ⚠️ لسه موجود (هيتشال في الدفعات الجاية)
- ملفات `Sub*.kt` و`SrtWriter` وزراير/شيتات ملف الترجمة اللي في شريط الترجمة وإعداد `auto_sub` وقايمة «ترجمات الفيديو» 🗂 ونسخ الترجمة المتعددة وحفظ ملف SRT جنب الفيديو بعد الترجمة. الكود ده بقى **ما حدش بينده عليه من المداخل المتشالة**، بس لسه ممكن يظهر من أماكن تانية (مثلًا زرار الملفات في الشريط).
- الدفعة 2: باقي واجهة السوفت صب والمسارات (`sfRun` وأخواتها) · الدفعة 3: حذف ملفات `Sub*` والاختبارات وتسجيلها في `deleted_features.txt` · الدفعة 4: النسخ المتعددة 🗂 وحفظ مكان الملف.
- **ما اتعملش compile ولا اتجرّب على جهاز.**

<details><summary>التفاصيل التقنية</summary>

`Player.kt`: حذف `softGate` · `autoSub` + `autoSubKey` · `castSubAuto` + `castSubTried` · `softAuto` + `softLateKey` + `onNoneIsHard` · كتلة `softLate` في `onTracksChanged` · سطرين في `startTranslation` (`softGate` و`sfClearForBatch`) · سطرين إخفاء المسار الأصلي بعد بدء الباتشات · سطرين `SubSel.needsChoice`/`sfChoiceDialog` في `trMainClick` · استدعاء `autoSub(); castSubAuto()` بعد التحميل · `remoteTrGuarded` بقت `run()`.
`TrPure.kt`: شيل `SOFT_*` و`softAct` و`sf_policy` من قايمة منع المزامنة. `Settings.kt`: شيل صف `sf_policy`. `TrPureExtras.kt`: شيل صفوف `softAct` و`sync ممنوع: sf_policy`.
البوابات الخمس محليًا ✅ (المالك الواحد · التوصيل · فصل المحركات · المانيفست · الشواهد).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1743.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrPure.kt
✏️ عدّل:   app/src/test/java/devtests/trpuretest/TrPureExtras.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1742-run402` (للرجوع: Actions ← Rollback)
