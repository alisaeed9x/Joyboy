# Joyboy v1997 — ذاكرة: المتصفح بيفلت تابات مش نشطة + تفتيح الواجهة

## اتصلح
- المتصفح بقى يفضّي ذاكرة التابات اللي مش شغّالة عليها وهو مش ظاهر، ويرجّعها زي ما كانت لما ترجع له.
- شاشة «التالي» في المشغّل بقت تفتح بسرعة بدل ما تتجمّد لحظة عند فتح الفيديو.
- محرك يوتيوب الداخلي بقى يتفلت من الذاكرة لما الجهاز يضغط علينا.

<details>
<summary>تفاصيل تقنية</summary>

- `MainTabDelegate.kt` (آخر الملف) — `parkInactiveTabs()` / `unparkTabs()`: كل تاب غير نشط بيتحفظ بـ`saveState` والـ`WebView` بتاعه بيتقفل عند `onStop`، وبيرجع بـ`restoreState` عند `onStart` (الصفحة + تاريخ الرجوع/التقدم). التاب النشط ما بيتلمسش. لو الاسترجاع فشل: الصفحة بتتفتح من رابطها.
- `MainActivity.kt:578-594` — `onStart` جديد بينادي `unparkTabs()`، و`onStop` بينادي `parkInactiveTabs()` بعد `saveTabs()`.
- `PoTokenProviderImpl.kt:325` — `releaseGenerator()` جديد: `resetCache()` كانت بتفضّي التوكن بس ومابتلمسش الـWebView، دي بتقفل المحرك فعليًا على المين ثريد.
- `YtMemoryBridge.kt` (جديد، youtubeapi) — مدخل عام: `releasePoToken()` و`warmNet()`.
- `Main.kt:1536,1543` — `onTrimMemory` / `onLowMemory` بينادوا `releasePoToken()`.
- `MtEngine.java:89` — `warmNet()` على خيط `TubePreconnect`: عميل OkHttp كان بيتبني على المين ثريد أول مرة (ظهر في تريس 1004ms مع `addOpenPathTimeout`).
- `NextPanel.kt:153-207` — `buildStrip` بقى أول 6 كروت في الفريم والباقي دفعات 6 عبر `post` مع `stripGen` يلغي الدفعات القديمة. كان 40 كارت (~160 view) في فريم واحد.
- `Main.kt` — تسخين يوتيوب: `measure`/`layout` بكامل الشاشة اتشالوا، بناء الشجرة بس.

</details>
