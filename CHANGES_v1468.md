# CHANGES v1468

1. [تحسين] ملف جديد EngineBlocks.kt: بلوكات المحركات القابلة للتوصيل — تعريف المحرك (معرّفه، اسمه، أيقونته، تاج tr_engine، أوضاع WAV/AAC/تفريغ-بس)، ريجستري ALL، current()، خطط translatePlan/transcribePlan، وبريستات السرعة (tr_gem_acc/fast/quick/bal) بقت بتتطبّق من مكان واحد.
2. [تحسين] Player.kt محايد للمحرك: geminiStart/startGeminiTranscribe/geminiAsk اتسمّوا engineStart/engineTranscribeStart/engineAsk وبيقرأوا كل حاجة من EngineBlocks.current() — مفيش معرّفات g_wav/g_aac/ai_only أو تاج "gem" مكتوبة في المشغل تاني.
3. [تحسين] قوائم اختيار المحرك في الشيتات (engineRow، kinds) بتتبني من EngineBlocks.ALL — إضافة محرك جديد = بلوك جديد في الملف من غير لمس المشغل.
4. [تحسين] تبديل أوضاع WAV/AAC وفرز قائمة الموديلات وأزرار «ترجم/تفريغ» بتستخدم بيانات البلوك.

ملحوظة نطاق: مسار ترجمة السوفت-صب (SubFileTr: جوجل/جيميناي) وشاشة المفاتيح (KeyDialog) سيباهم زي ما هما — دي منظومات منفصلة عن محرك التشغيل، وأسماء أكشنات الريموت (tr_gem_*) جزء من بروتوكول الموبايل/التلفزيون.

الكود اتفحص آليًا (توازن أقواس + تطابق مواضع التعديل) لكنه **ما اتجرّبش على جهاز**.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1468.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngineBlocks.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1467-run277` (للرجوع: Actions ← Rollback)
