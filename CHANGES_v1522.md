# Joyboy v1522 — نهاية خطة الفصل (الحالة المشتركة + سجل المحركات) + زرار «السجل» في الشريط السفلي

> **ما اتعملش compile ولا اتجرّب على جهاز.** البيلد على GitHub هو الفيصل.

دمج v1520+v1521+v1522 في حزمة واحدة بطلب علي.

## ✨ الجديد — الحالة المشتركة (W4)
- حالة WAV/AAC المشتركة في المعالج والهجرات بقت بتتقال وتتكتب عن طريق المحرك الحالي (`modeWav`/`modeAac`) بدل حقول كانت باسم جيميناي.
- سجل أخطاء الحفظ في المشغّل اتسمّى `Player:engineSave` بدل اسم كان مربوط بجيميناي.
- تعليقات الكود اتعادت صياغتها بأسماء محايدة (الواجهة/المشغّل/الإعدادات مافيهاش إشارة لمحرك بعينه).

## ✨ الجديد — سجل المحركات (W5)
- ملف جديد `EngineList.kt`: تسجيل المحركات كله في مكان واحد — `EngineRegistry` بقى بيفوّض ليه وما بقاش فيه أي ذكر لجيميناي.
- `docs/ENGINE_TEMPLATE.md`: قالب إضافة محرك جديد خطوة بخطوة.
- اختبار العزل اتوسّع بفحص إن التسجيل كله في EngineList، وبوابة الحدود بقت صفر مخالفات على الشجرة دي — وده آخر جزء في خطة الفصل النهائي.

## ✨ الجديد — زرار «السجل» (بطلب علي)
- زرار 🕘 «السجل» في الشريط السفلي بين المتصفح وعدّاد الداتا بلافتة سطرين («سجل» / «المشاهدات») — بيفتح نفس شاشة السجل الموحّدة (المشاهدة/التحميلات: الكل · ميديا · يوتيوب · المتصفح) وأي عنصر بيتشغّل من مكانه زي زرار السجل العلوي بالظبط.
- أيقونة السجل العلوية زي ما هي — مفيش حاجة اتشالت.
- الزرار بيظهر كمان جوه يوتيوب (نفس المكان)، وفي الشاشات التانية اللي فيها الشريط بيفتح الرئيسية على السجل.
- لو عامل تخصيص للشريط قبل كده: «السجل» بيتضاف بعد المتصفح لوحده من غير ما يغيّر باقي ترتيبك، وتقدر تشيله من شاشة التخصيص (اتضاف في الاختيارات).

## 📌 ملحوظة
- W4 إعادة تسمية وتنظيم بس — مفيش تغيير مقصود في السلوك. بوابة الفصل (CI report-only) المفروض توصل صفر مع الحزمة دي.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1522.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngineList.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LegacyMigrations.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NavCustom.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Presets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
➕ أضاف:  docs/ENGINE_TEMPLATE.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1520-run330` (للرجوع: Actions ← Rollback)
