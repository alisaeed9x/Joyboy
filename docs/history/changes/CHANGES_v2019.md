# Joyboy v2019 — تاب يوتيوب في أول تشغيل + إصلاح بيلد v2018

## اتصلح
- أول تشغيل بعد مسح داتا التطبيق: تاب يوتيوب كان بيفتح على قايمة الفيديوهات المحلية بدل صفحة يوتيوب. بقى يفتح صفحة يوتيوب عادي.
- بيلد v2018 كان واقف على خطأ في ملف الإعدادات (build.gradle.kts)، اتصلح.

## تحسين
- (من v2018) مكتبة مانع الإعلانات بقت تتنزّل أول تشغيل بدل ما تكون جوه الـAPK — حوالي ٥ ميجا أقل.

<details>
<summary>تفاصيل تقنية</summary>

- `Main.kt:866-871` — `showTabFn`: لو `i == 4` و`ytUi == null` بنبني صفحة يوتيوب **قبل** حساب `prevView`/`target`. قبل كده كانت بتتبني بعدهم، فـ`vis(ytUi?.root, true)` كانت بتتخطى (null) و`vis(lib.root, false)` كانت بتتخطى برضه لأن `animOn && v === prevView`، فالصفحة القديمة تفضل ظاهرة.
- `app/build.gradle.kts:70` — تعليق `//` كان في آخر سطر `packaging { … }` فبلع القوسين المقفولين: `Syntax error: Expecting '}'` في السطر 171. التعليق اتشال.
- باقي v2018 زي ما هي: `NativeLibs` entry + استبعاد `libadblockrust.so` + `QuiverGuardNative.loader` + حراس `preload`/`compile`.

</details>
