# Joyboy v2136 — المشغّلات أول الإعدادات + المتصفح/يوتيوب يفتحوا المشغّل المختار + شكل الترجمة موحّد

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **المتصفح كان بيفتح المشغّل الأساسي حتى لو مختار Lite:** دلوقتي بيفتح المشغّل اللي مختاره.
- **يوتيوب كان بيفتح المشغّل الأساسي لما تدخل صفحة فيديو:** لو المختار مشغّل من غير «صفحة مشاهدة» (زي Lite) بيفتح فيه على طول. صفحة المشاهدة (الفيديو فوق وتحته تعليقات وقنوات) لسه للمشغّل الأساسي بس.

## ✨ جديد
- **«🎬 المشغّلات» بقت أول قسم في الإعدادات:** اختيار المشغّل الافتراضي والتبديل بينهم، وتحته إعدادات كل مشغّل لوحده (أماكن الأزرار + اختصار لإعدادات المشغّل + اختصار لـ«شكل الترجمة» المشترك).
- **الجملة المترجمة في مشغّل Lite بقت بنفس شكل وأنيميشن المشغّل الأساسي بالظبط** (الخط · الحجم · الخلفية · الألوان · 13 أنيميشن دخول · سطرين). أي تغيير في «شكل الترجمة» بيظهر في الاتنين، ومكان الجملة الرأسي ليه إعداد خاص بكل مشغّل.

## ⚠️ ما اتعملش لسه (باتشات جاية)
- **قايمة إعدادات الترجمة وأزرارها (إعداد · جمل · لوج)** لسه مش مشتركة: كودها جوه المشغّل الأساسي ومرتبط بحوالي 48 دالة منه، فمحتاجة تتفصل على مراحل.
- **النقط الخضرا بتاعة الجمل على شريط التقدّم** لسه في الأساسي بس.

<details><summary>التفاصيل التقنية</summary>

- `JoyHost.playerClass` (clint) ← يسجّله `JoyApp` من `PlayerRegistry.chosen()`؛ `playerIntent` بيستخدمه بدل `PlayerActivity` الثابت.
- `PlayerPlug.ytPageClass` (افتراضي null؛ الأساسي = `PlayerYtActivity`) · `Main.ytStart`/`ytStartPage`: من غيره بيعدّوا على `PlayerLauncher`.
- `PlayerPlug.settingsTab`/`settingsNote` · `PlayersUi.panel(openTab)` · قسم `players` أول `SettingsTabs.sections` وتبويبه أول `TabbedDialog` في `Main`.
- `NvTrApi`: اتشال `cueAt` وزاد `subView`/`subShow`؛ `NvTrImpl` بيبني `SubtitleView` ويغذّيه بـ`SubStyle.load` (بيتبدّل بس لو اتغيّر)؛ `NvTrLayer` بيعرضه بـ`AndroidView` وبياخد `verticalOffsetFraction` بس.
- `VideoScreen`: شيل بارامترات الحجم/الخلفية/الخط/العريض/اللون الخاصة بـLite من نداء `NvTrLayer`.
- حارس `check_decision_owners` بيشتكي من `joy_acc_d`/`joy_acc_l` — قديم وموجود قبل النسخة دي، ما اتلمسش.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2136.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayersUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyClassicPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/NvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/VideoScreen.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2135-run578` (للرجوع: Actions ← Rollback)
