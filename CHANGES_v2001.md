# Joyboy v2001 — الزرار الأحمر يمسح فيديوهات الموقع · شيل صفحة اللودنج · أنيميشن موحّد · بلور المشغّل · تسخين الخط (فوق v2000)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **الزرار الأحمر 🚨 في المتصفح ما كانش بيمسح الفيديوهات المصطادة من «سجل الفيديوهات» في الميديا.** دلوقتي بيمسح كل الفيديوهات اللي جاية من الموقع المفتوح لحظة الضغط (حتى المخفية) + صورها المصغّرة، لو الموقع مش معروف بيمسح كل المصطادة. (`JoyHost.panicHost` بيتحسب قبل الرجوع لجوجل · `JoyApp.onPanic` · `WebVideos.wipeByHost`.) قايمة الميديا بتتحدّث لما ترجع لها.
- **صفحة اللودنج في الميديا** (سبينر + مستطيل بيج): اتشالت. حالة «بيحمّل» دلوقتي مفيهاش صندوق ولا سبينر — الهيكل الرمادي الساكن بس لحد ما القايمة تيجي. زرار الحالة مش بيظهر لو نصه فاضي (ده كان المستطيل البيج).

## ✨ اتغيّر
- **أنيميشن دخول/خروج الشاشات موحّد** (`act_enter` · `act_exit` · `act_stay` · `browse_to_front_enter` · `mobile_stay` · `mobile_fade_out`): دخول فيد 220ms وخروج فيد 120ms، من غير طلوع/نزول/تكبير. نفس أرقام التبويبات (220ms) والنوافذ المنبثقة. أنيميشن يوتيوب (`YtPageWindowAnim`) والمشغّل بيفضلوا لأنهم «طبقة فوق» مش تنقل.
- **بلور خلفية المشغّل الموسيقي** (`MusicUi.artBg`) اتقفل.
- **تسخين الخطوط** في خيط خلفي وقت التشغيل (`Prewarm`) عشان أول رسم لمركز التحميل ما يستناش 800ms في `getTypefaceNative` على الواجهة.

## ⚠️ ما اتعملش (وليه)
- **توحيد باقي النوافذ المنبثقة** (≈45 `Dialog(` مباشر بأنماط مختلفة منها صفحات كاملة، 5 `PopupWindow`، 13 `PopupMenu`، وCompose `DropdownMenu`/`ModalBottomSheet`): ما اتلمسوش. تغيير ستايل النوافذ عمومًا من غير compile ولا تجربة ممكن يبوّظ شكل شاشات كتير (خصوصًا التلفزيون). اللي على `Glass` بس موحّد (v2000).
- **بلور `AllRail`** (تغبيش الفيديوهات المخفية 🚨) ما اتشالش لأنه وظيفة خصوصية مش زينة.
- **أول فتح للمتصفح** (`ClintSnackbarHost`/تهيئة Compose + WebView) و**القراءات الأثقل على الخيط الرئيسي وقت البداية**: محتاجين قياس من لوج ✅ بعد الباتش ده.
- **وقت البيلد**: ما اتغيّرش. القياس الحقيقي (v2000: 392ث، v1999: 506ث) بيقول إن `gradle :app:assembleDebug` لوحده 306–406ث، والاختبارات والبوابات كلها ≈35ث. فتوفير الوقت الحقيقي في الكومبايل نفسه (R8 `joyMinify` وتلات APK)، و`AI_GUIDE.md` بيمنع تغييرهم من غير طلب صريح من علي.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2001.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Prewarm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/WebVideos.kt
✏️ عدّل:   app/src/main/res/anim/act_enter.xml
✏️ عدّل:   app/src/main/res/anim/act_exit.xml
✏️ عدّل:   app/src/main/res/anim/act_stay.xml
✏️ عدّل:   app/src/main/res/anim/browse_to_front_enter.xml
✏️ عدّل:   app/src/main/res/anim/mobile_fade_out.xml
✏️ عدّل:   app/src/main/res/anim/mobile_stay.xml
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2000-run470` (للرجوع: Actions ← Rollback)
