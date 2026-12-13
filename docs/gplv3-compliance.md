# امتثال GPLv3 بعد دمج Clint Browser

> موديول `:clint` = Clint Browser (https://github.com/jhaiian/ClintBrowser) بترخيص **GPL-3.0**.
> من لحظة دخوله في البناء، أي APK فيه `:clint` لازم ينزل ومعه اللي في الملف ده. القائمة دي شرط نشر، مش اختياري.

## 1) المصدر المطابق لكل APK (Corresponding Source)
- كل إصدار (release) لازم يذكر **الكوميت بالظبط** اللي اتبنى منه، بلينك شجرة المصدر:
  `https://github.com/alisaeed9x/Joyboy/tree/<full-sha>`
- "المصدر المطابق" = كود التطبيق + **سكربتات البناء** (Gradle files · `settings.gradle.kts` · `versions.gradle` · `app/build.gradle.kts` · `clint/build.gradle.kts` · wrapper/setup) + مانيفستات + موارد. كل ده موجود في نفس الكوميت، فاللينك بيكفيه.
- ممنوع أي APK من الفرع أو من main فيه `:clint` ينشر من غير سطر المصدر ده جانب الإصدار.

## 2) حقوق النشر والإسناد (متتشالش أبدًا)
- كل ملفات `clint/**` تفضل زي ما هي بحقوقها وتعليقاتها الأصلية.
- ملفات الإسناد الأصلية في الجذر (Attribution.md · Contributors.md · LICENSE) بتفضل موجودة.
- شيل اسم/لوجو Clint من **الواجهة** = براندنج Joyboy. **مش** إذن نشيل إشعارات قانونية أو حقوق من الكود/الملفات.

## 3) تعديلاتنا (Modifications)
لازم تتوثق في كل إصدار. التعديلات لحد دلوقتي:
1. الموديول اتحوّل من `com.android.application` لـ`com.android.library` (namespace فضل `com.jhaiian.clint`) — `clint/build.gradle.kts`.
2. مانيفست المكتبة: شيل سمات `application` (label/icon/roundIcon/theme/allowBackup/requestLegacyExternalStorage) وشيل `<intent-filter>` بتاعة LAUNCHER، وشيل `WRITE_EXTERNAL_STORAGE` المكرر — عشان الدمج مع Joyboy.
3. شيل `colorpicker-compose` (مبنية بـKotlin 2.4 مش متوافقة مع Kotlin المدمج في AGP 9) واستبدالها بمنتقي ألوان مدمج في `ui/ClintColorPicker.kt` (نفس الواجهة العامة).
4. إصلاحات توافق Kotlin 2.2: `when` شامل في `downloads/DownloadLog.kt`، و`return` جوه expression body في `downloads/ParallelDownloader.kt`.
5. (لاحقًا) شيل شاشات: profiles · parental · userscripts · customtheme · update/donation · appicon · backup · shortcut manager.
6. (لاحقًا) ربط الالتقاط بمشغّل Joyboy + Activity/نقطة فتح واحدة.

## 4) قبل أي توزيع لعلي
- [ ] LICENSE (GPL-3.0) موجود في الجذر.
- [ ] ملف الإسناد موجود، وإشعارات Clint الأصلية متلمستش.
- [ ] سطر المصدر بالكوميت الكامل جانب الإصدار (release notes أو رسالة التسليم).
- [ ] قائمة التعديلات محدّثة (البند 3).
- [ ] التأكد إن **أي** APK قابل للتحميل من الفرع أو من main فيه `:clint` ماشي على القواعد دي — مش الـtagged releases بس.
