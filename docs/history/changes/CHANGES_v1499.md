# v1499

> **ما اتجرّبش على جهاز.** S8 من خطة فصل المحرك: شاشات إعدادات الترجمة بتتبني من إعدادات المحرك.

1. [ميزة] `EngineChoice` في عقد المحرك: كل محرك بيعلن إعدادات الاختيار بتاعته (عنوان · شرح · خيارات · رسائل تأكيد). `GemPlug` بيعلن «🎯 تدقيق السماع بمفتاحين».
2. [تحسين] قايمة ⚙ على المشغّل وصفحة إعدادات الموبايل بيرسموا الشرائح من `EngineRegistry.current().choices` بدل كود التسميع المزدوج المكتوب. أمر الموبايل بقى `mset:set:<key>:<n>` وحالة التلفزيون بتبعت `ms_ch`.
3. [تحسين] سطر الموديل في الإعدادات من `plug.modelNote()`.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1499.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1498-run308` (للرجوع: Actions ← Rollback)
