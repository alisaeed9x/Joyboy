# v1471 — تنظيف شامل لبقايا المحركات القديمة (تنفيذ خطة علي كلها في موجة واحدة)

1. [حذف] LocalKey (المفتاح المحلي الوهمي local-offline-no-key) اتحذف بالكامل: الفلاتر والفروع من Core وEngine وKeyStatus وPlayer وSubFileTr وTrWizard، وبعدين الكلاس نفسه
2. [حذف] دوال Strict الثابتة (mt / noGemini / noGemKeys / hideTrOpts / MT) وكل مواضع استخدامها في المشغل والمحرك — ملف Strict فضل فيه id() والرسايل بس
3. [حذف] val omni = false وفروع if (omni || strict) من Core.snapshot
4. [حذف] فرع keyless من Engine بالكامل + نظام «نبذة المصطلحات» الميّت (noteTick/noteWork) اللي كان متقيّد بيه
5. [تحسين] النصوص الظاهرة للمستخدم: وصف قسم المفاتيح من غير «جروك» · رسالة NoKey بقت «مفيش مفتاح جيميناي — ضيف مفتاح من الإعدادات» · رسايل Strict من غير كلام الأوضاع التلاتة والفصحى
6. [تحسين] تطهير كل التعليقات القديمة اللي بتذكر جروك/ويشبر/أوفلاين/جوجل/FreeLLM كمحركات من ١٠ ملفات (Pipe, TrWizard, Engine, AudioIO, AudioEnc, ModePrompts, Player, Core, build.gradle.kts)
7. [تحسين] إعادة تسمية أمر الريموت tr_gtx ← tr_gem_audio في المشغل والموبايل مع بعض
8. [حذف] ملف termux_omniroute.sh من جذر المشروع + السطرين المعلّقين بتاعة googleTranslateNow من Player

ملحوظة: الهجرات (migrations) في Main.kt فضلت زي ما هي عمدًا — بتمسح بقايا الإعدادات القديمة من أجهزة المستخدمين.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1471.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AudioEnc.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AudioIO.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Engine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeyStatus.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModePrompts.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Pipe.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Strict.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubFileTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrProfile.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrWizard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VisualMode.kt
🗑️ حذف:   termux_omniroute.sh
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1470-run280` (للرجوع: Actions ← Rollback)
