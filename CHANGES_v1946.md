# Joyboy v1946 — ألوان المتصفح = ألوان البرنامج · شاهد أيضاً · التحديث من مركز التحميل · كبسولات الشريط (فوق v1945)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **«شاهد أيضاً»**: لو الفيديو لوحده في الفولدر الزرار مابقاش بيظهر (كان بيحسب الفيديو الحالي نفسه كأنه فيديو تاني).
- **تحديث البرنامج**: كان ممكن يبدأ تنزيلين مع بعض ويعدّي ١٠٠٪. دلوقتي التحديث بيتنزّل من **مركز التحميل بتاع المتصفح** (نفس الباتشة والتنزيلات)، ولو بيتنزّل أو متوقف بيكمّله بدل ما يبدأ من الأول.

## ✨ جديد
- **ألوان المتصفح زي البرنامج**: الأكسنت الافتراضي بقى «Joyboy»: كريمي في الفاتح وأسود أموليد في الداكن، ووضع فاتح/داكن/نظام المتصفح بيتبع البرنامج.
- **محرك ثيمات المتصفح شغّال زي ما هو ومربوط بالبرنامج**: لو غيّرت الثيم أو لون التمييز من المتصفح بيتغيّر في البرنامج كله، ولو غيّرت لون التمييز من «تصميم التطبيق» بيتغيّر في المتصفح.
- **التحديث في التنزيلات**: أول ما تدوس تحديث (من الإشعار أو من «مركز التحديث») بتفتح صفحة التنزيلات والتحديث بيتنزّل فيها، وأول ما يخلص بيسألك «تثبيت؟».
- **المزيد ← 🌐 إعدادات المتصفح**: اختصار لإعدادات المتصفح.
- **شريطا المتصفح السفليين كبسولتين عايمتين** (أطراف مدوّرة وحافة زجاجية وهوامش) زي صفحة الميديا، مش شريط مسطّح لحافة الشاشة.

## ⚠️ خد بالك
- أول فتحة للمتصفح بعد التحديث بتظبّط الأكسنت على Joyboy والصبغة على «بدون صبغة» مرة واحدة بس.
- الكبسولتين في المتصفح لونهم صلب مش بلور حي فوق الصفحة (عشان الرعشة اللي كانت بتحصل قبل كده).
- لو اخترت لون تمييز من المتصفح الألوان الأساسية (الكريمي/الأموليد) بتفضل، واللون المختار هو اللي بيتغيّر بس.

<details><summary>التفاصيل التقنية</summary>

- `Player.railShouldSeeAlso`: استبعاد الفيديو الحالي من إخوات الفولدر.
- Clint: أكسنت `joyboy` جديد في `AccentPalettes`/`AccentOptions` (الافتراضي)، و`resolveClintTheme` بيعتمد أساس Joyboy كـ«بدون صبغة» ويطبّق `JoyHost.accentOverride` على primary.
- `JoyHost`: `appMode`/`setAppMode`/`appAccent`/`setAppAccent`/`onDownloadDone` + `syncIn`/`themeChanged`/`accentChanged` (متنادين من `ClintActivity`).
- `Themes.current` بيقرا `joy_acc_l`/`joy_acc_d` (بيدخلوا في مفتاح الكاش)، و`JoyApp` بيوصّل المقابض، و`followMeeTubeTheme` بيعيد بناء الشاشات لما اللون يتغيّر.
- `Upd.viaBrowser` ← `ClintDownloadManager.enqueue` باسم `JoyboyUpd-<tag>[-s].apk`، و`Upd.onBrowserDownloadDone` ينسخه لمكان الملف الجاهز ويسأل «تثبيت؟» (التلفزيون لسه على المسار القديم).
- `BottomNav.moreGroups`: عنصر «إعدادات المتصفح» ← `SettingsActivity`.
- `JoyboyBrowserBar.capsule` + هوامش في `JoyHost.wrap`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1946.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Theme.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Upd.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/base/ClintActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/ClintDownloadManager.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/ui/theme/AccentOptions.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/ui/theme/AccentPalettes.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/ui/theme/AppearancePrefs.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/ui/theme/ClintThemeResolver.kt
✏️ عدّل:   clint/src/main/res/values/strings.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1945-run456` (للرجوع: Actions ← Rollback)
