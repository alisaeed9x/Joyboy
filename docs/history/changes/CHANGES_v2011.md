# Joyboy v2011 — مفيش فريم أبيض + القايمة مابتفضاش لوحدها

## اتصلح
- الفريم الأبيض اللي كان بيظهر قبل ما تفتح صفحة الفيديوهات. بقى يفتح على لون التطبيق الغامق على طول.
- القايمة كانت بتفضى وتقول «مفيش فيديوهات اتلاقت» وهي فيها 275 فيديو، وبعدين ترجع تاني. دلوقتي الفحص لو رجع فاضي والقايمة مليانة، القايمة بتفضل زي ما هي.
- ولو الفحص لسه شغّال، بتشوف شكل التحميل (سكلتون) بدل رسالة «مفيش فيديوهات».

## خد بالك
- زرار 🔄 لسه بيعمل فحص جديد من الأول ويعرض النتيجة زي ما هي، حتى لو فاضية.

<details>
<summary>تفاصيل تقنية</summary>

- `app/src/main/res/values/themes_splash.xml` — ثيم `AppMainPlain` (ثيم MainActivity في المانيفست سطر 65): `windowBackground` من `@drawable/splash_window` لـ `@drawable/splash_window_joy`. السبب: `@color/splash_bg` = `#FFFFFFFF` في الوضع النهاري (`values/colors_splash.xml:2`) فأول فريم كان أبيض.
- `app/src/main/res/values-v31/themes_splash.xml` — نفس التغيير + `windowSplashScreenBackground` من `@color/splash_bg` لـ `@color/joy_splash_bg`.
- `LibraryUi.kt:734` — `private var scanning = false`، بيتظبط في `showScanning()` (`:725`) و`showVideos()` (`:736`).
- `LibraryUi.kt:741` — نتيجة فحص فاضية مابتلمسش قايمة مليانة إلا لو الفحص من المستخدم (`userRefresh`).
- `LibraryUi.kt:951` — وقت الفحص بيعرض سكلتون بدل حالة «مفيش فيديوهات».
- `Main.kt:1064` — تعليق v2010 كان فيه اسم كلاس محرك، اتغيّر عشان بوابة `no_gemini_build.sh`.

</details>
