# Joyboy v1954 — بث مباشر في مشغّل Joyboy · تجهيز مسبق للمتصفح ويوتيوب · أزرار مسح السجل · بلور المتصفح من غير رعشة (فوق v1953)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **البث المباشر من المتصفح في مشغّل Joyboy**: كان بيتعامل معاه زي فيديو عادي (كاش وتنزيل كامل بعد 25 ثانية = تنزيل ما بيخلصش). دلوقتي البث بيتشغّل لايف من غير كاش ومن غير تنزيل، ولو وقف أو اللينك خلص بيجرّب تاني وبيعرض تجديد اللينك بدل رسالة يوتيوب.
- **رعشة المتصفح**: البلور رجع للشريطين بس بطريقة تانية: لقطة ثابتة مبلّرة للصفحة اللي تحتهم. وانت بتسكرول البلور بيخفت والشريط يبان بلونه، ولما تقف ثانية صغيرة بيرجع البلور بهدوء. مفيش بلور حي بيتحسب مع كل فريم.

## ✨ جديد
- **تجهيز مسبق في الخلفية**: بعد ما التطبيق يفتح بشوية بيجهّز المتصفح (محرك الصفحات وسجل التصفح) ويجهّز يوتيوب وهو مخفي، فالدخول عليهم يبقى أسرع.
- **صفحة المتصفح الرئيسية**: زرار «🗑 مسح» جنب «الأخيرة» بيمسح السجل.
- **مربع البحث**: زرار «🗑 مسح سجل البحث» فوق الاقتراحات لما الخانة تبقى فاضية.
- **زرار الطوارئ 🚨**: بقى كمان يمسح سجل البحث وآخر الصفحات وآخر الفيديوهات (سجل المشاهدة)، فالرئيسية تبقى على بياض.

## ⚠️ خد بالك
- «مسح» الأخيرة وسجل البحث بيمسحوا سجل المتصفح كله للبروفايل الحالي (هما نفس السجل).
- لو البلور اتعب الصفحة: Cfg `browser_frost` = false بيرجّع الشفافية العادية.
- لو لسه فيه بث مش بيشتغل: ابعت سطور 🌐❌ و ❌ من اللوج.

<details><summary>التفاصيل التقنية</summary>

- `JoyHost.playStream(live)` / `playMedia`: `live = media.isLive || (HLS من غير مدة ولا تقدير)` ← extra `live` ← `Player.liveSrc` (من غير NetCache ولا resume)؛ `downloadFallback` بيتجاهل `isCurrentMediaItemLive`؛ خطأ البث الجاي من المتصفح: `hlsSniffRetryOnce`/`refRetryOnce` ثم `offerLinkRefresh`.
- `JoyFrost` (جديد): لقطة 0.2× بـ`View.draw` على Bitmap صغير، `RenderEffect` بلور 16 (أندرويد 12+)، مراقبة `scrollY` بتاع الـWebView، تحديث كل 3ث وهو ثابت؛ مربوط من `JoyApp` عبر `JoyHost.glassSource` (بيرجّع null).
- `Prewarm` (جديد) + `Main.onCreate` + `YtProUi.preload`.
- `HomeRecentSection(onClear)` · `SearchOverlay(onClearHistory)` · `MainUiDelegate.onSuggestionHistoryClear`.
- `JoyHost.panic` + `JoyApp` `onPanic` (`PlayerActivity.panicClose` · `PlayTarget.wipeWatchHistory` · `BrowserStore.clearHistory` · `clearTvHistory`).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1954.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/JoyFrost.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/Prewarm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainScreen.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/SearchOverlay.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainUiDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/home/ClintHome.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/home/HomeSections.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1953-run464` (للرجوع: Actions ← Rollback)
