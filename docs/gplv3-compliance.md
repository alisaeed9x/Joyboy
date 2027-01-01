# امتثال GPLv3 بعد دمج Clint Browser

> موديول `:clint` = Clint Browser (https://github.com/jhaiian/ClintBrowser) بترخيص **GPL-3.0**.
> الكوميت اللي اتعمل منه الـvendor: `a1464ebc6b07ec83045e899e5fc732cf04bd5717` (v1.3.0).
> ملفات الإسناد الأصلية اتنسخت زي ما هي جوه الموديول: `clint/LICENSE` · `clint/Attribution.md` · `clint/Contributors.md`.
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
5. ربط الالتقاط بمشغّل Joyboy: `VideoPreviewActivity.startDirect` بقت بتفتح `com.tttt.subtitler.PlayerActivity` (بـ`setClassName`) وترجع لمعاينة Clint لو فشلت.
6. نقطة فتح واحدة للمتصفح: `Main.openClintBrowser(url)` في `Main.kt` بدل `BrowserActivity` القديمة (8 مواضع).
7. **شيل الأسطح الزيادة** (كل واحدة اتبنت واختبرت لوحدها):
   - شاشات التبرع (supportclint) وشاشات/فحص تحديث التطبيق (update · settings/update) — الحزم والمداخل والمانيفست.
   - userscripts: الحزمة كلها + صف الإعدادات + توگل القائمة + حقن السكربتات في الـWebView + نسخها الاحتياطي.
   - profiles: شاشات البروفايلات والمنتقي وزر الشريط ومدخل الإعدادات و«تبويب بروفايل جديد» ومدخل الرئيسية. **البروفايل الضمني الواحد باقي كمفتاح تخزين داخلي** (بتستخدمه صلاحيات المواقع والاختصارات).
   - customtheme: محرر الثيمات المخصّصة وقائمتها ومعاينتها + صف الإعدادات. محرّك حل الثيم (`resolveCustomPalette` · `resolveThemeChrome`) باقي لأن شريط التطبيق بيستخدمه.
   - appicon: مبدّل أيقونة التطبيق + 11 `activity-alias` للأيقونات البديلة (الاختصارات بقت على `MainActivity` مباشرة).
   - مانع المواقع بالفئات (blocker): الحزمة كلها (المحرك · الفئات · صفحة الحجب · المواقع الإضافية) + الإعدادات + توگل القائمة + حجب الـWebView + فحص الـgrabber + النسخ الاحتياطي. **Quiver Guard (حجب الإعلانات/التتبّع) باقي كما هو.**
   - مدير الاختصارات: شاشات الإدارة والتعديل وإعادة الترتيب والـoverrides. محرر أيقونة «إنشاء اختصار» باقي (بيستخدمه `CreateShortcutDialog`).
8. البراندنج: اسم المنتج في نصوص الواجهة بقى «Joyboy» (680 نص في 12 لغة)، وشعار Clint (ساعة بنفسجية) اتبدّل بعلامة Joyboy (`ic_clint_logo.xml`). **إشعار حقوق Clint وإشعار العلامات التجارية ولينك المصدر الأصلي في شاشة About اتسابوا زي ما هم بالحرف.**
9. معرّفات داخلية (أسماء جسور JS · أسماء Threads · وسوم WakeLock) لسه فيها كلمة Clint — مش ظاهرة للمستخدم ومتسيبة عمدًا عشان مفيش داعي نلمس كود شغّال.

## 4) قبل أي توزيع لعلي
- [ ] LICENSE (GPL-3.0) موجود في الجذر.
- [ ] ملف الإسناد موجود، وإشعارات Clint الأصلية متلمستش.
- [ ] سطر المصدر بالكوميت الكامل جانب الإصدار (release notes أو رسالة التسليم).
- [ ] قائمة التعديلات محدّثة (البند 3).
- [ ] التأكد إن **أي** APK قابل للتحميل من الفرع أو من main فيه `:clint` ماشي على القواعد دي — مش الـtagged releases بس.
