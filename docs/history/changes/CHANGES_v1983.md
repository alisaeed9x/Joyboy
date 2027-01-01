# Joyboy v1983 — البطء: شغل خيط الواجهة اتنقل بره (8 بنود في باتش واحد)

السلوك زي ما هو — اللي اتغيّر هو **فين** الشغل بيحصل.

1. **`LibraryUi.kt`** — قراءة `newKeys`/`hidden`/`known` من الـconstructor (4 قراءات ملفات) اتنقلت لتحميل واحد في الخلفية (`loadStateBg()` من `init`)؛ و`diff()` بقى بيحسب من الذاكرة ويكتب الملفين على خيط خلفي.
2. **`CheckLog.kt`** — الكتابة على القرص بقت في طابور + كاتب واحد على خيط خلفي (دفعات، كل 300ms) + `flush()` بتتنادى من `Main.onPause`.
3. **`Recents.kt`** — كاش في الذاكرة (`load` بترجّع الكاش، `save` بيحدّثه) بدل قراءة `recent.json` كل مرة.
4. **`Core.kt`** — `PromptStore.init` و`ModelDl.init` (اللي بيقرا `.dlstate.json`) خرجوا من `onCreate` لخيط خلفي.
5. **`YtSnap.kt`** — كاش في الذاكرة لكل تبويب (كان `readText` + parse JSON في كل attach).
6. **`HomepageBackground.kt`** — ترحيل صورة الهوم مرة واحدة على خيط خلفي بدل ما يتنفّذ جوه الـcomposition في كل مرة.
7. **`HomepageBackground.kt`** — فك صورة الهوم بـ`inSampleSize` على مقاس الشاشة بدل الحجم الكامل · **`ClintHome.kt`** — البارالاكس بقى بـ`offset{}` بدل `translationY` جوه `graphicsLayer` (ده كان الـ1202ms jank).
8. **`Main.kt`** — تسخين صفحة يوتيوب: بناء + أول `measure/layout` في وقت فاضي بدري بدل ما يقع بعد الدوسة.
