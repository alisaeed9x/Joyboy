# Joyboy v2037 — لغة حركة واحدة بارتداد لكل البرنامج (منحنى Skipii) + حركة فتح/قفل/تبديل فيديو يوتيوب

> **ما اتعملش compile ولا اتجرّب على جهاز.**
> ده بيلغي تصميم v1990/v1991 (تلاشي + إزاحة 12dp) وv1347 (فتح/قفل فوري ليوتيوب) بطلب علي الجديد: «كل الأنيميشنز متسقة وفيها ارتداد، مش مجرد فيدنج».

## ✨ جديد
- **منحنى واحد بارتداد لكل حاجة**: `Motion.BOUNCE` = `cubic-bezier(0.35, 0, 0.15, 1.12)` (نفس منحنى Skipii: بداية بطيئة وتجاوز خفيف واستقرار) · فتح 480ms · قفل 380ms (`BOUNCE_CLOSE` من غير ارتداد). نسخته XML: `res/interpolator/joy_bounce.xml`.
- **فتح صفحة فيديو يوتيوب من الرئيسية**: الصفحة بتكبر من مكان الكارت المضغوط بارتداد 480ms (`Motion.morphIn`، pivot على مركز الكارت لو معروف).
- **قفل صفحة الفيديو**: بتصغر وتتلاشى ناحية المشغّل المصغّر 380ms (`Motion.morphOut`) — بس لو القفل بالرجوع (`close(true)`)؛ القفل البرمجي بيفضل فوري.
- **فيديو تاني من القايمة اللي تحت**: المحتوى بيطلع بارتداد (`Motion.bounceSwap`: من تحت 28dp + تكبير من 0.96).
- **انتقال الصفحات (تبويبات Main)**: الصفحة الداخلة بتطلع من تحت (24dp) وتكبر من 0.93 بارتداد 440ms، **من غير إزاحة أفقية** (اللي كانت بتبان «شمال لليمين»)؛ الخارجة تتلاشى وتصغر لـ0.97.
- **انتقال الشاشات المنفصلة (المتصفح · التحميل · الملفات)**: `page_in_left` / `act_enter` / `browse_to_front_enter` بقوا تكبير 0.93 + صعود 3% + ارتداد 460ms؛ `page_out` / `act_exit` / `mobile_fade_out` تلاشي + تصغير 180ms.
- **النوافذ والشيتات والقوايم**: دخول بتكبير من 0.82 + ارتداد 340ms وخروج 180ms (`Glass.enter/exit` + `joy_popup_enter` + `Motion.popIn`).
- **القوايم (ListView) وعناصر الشيتات**: كل بند بيدخل بارتداد (ارتفاع 20dp + تكبير من 0.92، 380ms، 38ms بين البند واللي بعده).

## ⚠️ ما اتعملش
- **Clint (المتصفح من جوه: Compose)**: حركات الداخل (`tween`/`fadeIn`/`slideIn`...) ما اتغيّرتش — بتحتاج جرد منفصل. الانتقال *لصفحة* المتصفح اتغيّر (فوق).
- **فتح/قفل أكتيفيتي Player نفسها** (`overridePendingTransition(0,0)` في `Player.kt`): ما اتلمسش — حركة فتح الصفحة بتتعمل جوه `YtWatchPage` (View) مش على مستوى الأكتيفيتي.
- **المورف الحقيقي بين الكارت والمشغّل المصغّر** (تحويل شريط التحكم لشريط التبويبات، سطح فيديو واحد): ما اتعملش (تغيير معماري، `docs/JOYBOY_SKIPII_MOTION_PLAN.md` م3).
- **أزرار الضغط (`press_3d`/`pressable`)** والسحب بالـspring (مؤشر الشريط السفلي): ما اتغيّروش — أصلًا فيهم ارتداد.
- لو الحركة تقيلة على جهازك: `Skins.dur` بيحترم إعداد تقليل الحركة، وكل الأرقام في `Motion.kt` سطر واحد.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2037.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Glass.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Motion.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtWatch.kt
✏️ عدّل:   app/src/main/res/anim/act_exit.xml
✏️ عدّل:   app/src/main/res/anim/browse_to_front_enter.xml
✏️ عدّل:   app/src/main/res/anim/joy_popup_enter.xml
✏️ عدّل:   app/src/main/res/anim/mobile_fade_out.xml
✏️ عدّل:   app/src/main/res/anim/page_in_left.xml
✏️ عدّل:   app/src/main/res/anim/page_out.xml
➕ أضاف:  app/src/main/res/interpolator/joy_bounce.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2036-run479` (للرجوع: Actions ← Rollback)
