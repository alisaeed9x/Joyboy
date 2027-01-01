# THEME_HANDOFF — ابدأ من هنا لتكملة Unified Global Theme Engine
آخر تحديث: 1/1/2027.

> **آخر تحديث — اختيار اللون ظهر (`ff133f5e`)**: Build APK نجح https://github.com/alisaeed9x/Joyboy/actions/runs/53105906146 (artifact `subtitler-theme-engine-universal-debug`). **ما اتجرّبش على جهاز.** بند D1 وE1 اتحلّوا: `Design.accIdx()` بقى شغّال في نيو، و`AppearanceUi.accentBody` فيه ألوان جاهزة + شريط لون حر (عن طريق `Themes.pushAccentToBrowser`، من غير محرك جديد). لسه `act.recreate()` عند قفل الشيت عشان العناصر غير المربوطة. `theme_audit.py check` عدّى؛ اختبار `ThemeCoreTest` المحلي ما اتشغّلش (النواة ما اتغيّرتش). المتطلبات الكاملة: `docs/refs/theme/SPEC.md`. صاحب المشروع مش مبرمج: رد عليه بالمصري المختصر.

## A. الحالة
- المرحلة: ١ (حصر) خلصت · ٢ (النواة الحية) **بدأت، مش كاملة**.
- الفرع: `theme-engine` (مرفوع على origin، متفرّع من `work` عند `548280cd` + كوميت تسجيل الطلب `e25055ad`). مش مدموج في `work` ولا `main`.
- آخر كوميت كود: `cff50ed4`. بعده `9f729e17` (توثيق) ثم كوميتات توثيق التسليم؛ اعرف الأخير بـ `git log -1 origin/theme-engine`.
- آخر بناء ناجح: Build APK على `cff50ed4`: https://github.com/alisaeed9x/Joyboy/actions/runs/53104379467 · artifact `subtitler-theme-engine-universal-debug` (١٦ ميجا، بيتمسح بعد مدة GitHub).
- اختبارات: ١٢/١٢ للنواة · اختبارات CI عدّت · **مفيش أي تجربة على جهاز**. التفاصيل في `THEME_TESTS.md`.

## كيف تبدأ
1. `AI_GUIDE.md` → `bash tools/work.sh start` → `docs/WORK.md` و`STATE.md` و`OPEN.md`.
2. `git fetch && git checkout theme-engine` → اقرا الملف ده كله.
3. `git status` و`git log --oneline -8` و`git log --oneline theme-engine..origin/work` (لو فيه جديد: `git rebase origin/work` وراجع `Ui.kt` و`Glass.kt`؛ `MAP.md`/`SYMBOLS.txt`/`STATE.md` لو تعارضوا أعد توليدهم بـ `python3 tools/gen_map.py`).
   (متوقع كوميت واحد على `work`: «مؤشر تسليم الثيمات» في `WORK.md` بس.)
4. `work.sh save/ship` بيشتغلوا على `work` بس. على `theme-engine` استخدم git عادي.
5. ماتعيدش الحصر الشامل؛ `THEME_COVERAGE.md` جاهز.

## B. المعمارية
| الملف (`app/src/main/java/com/tttt/subtitler/`) | فيه |
|---|---|
| `ThemeCore.kt` (Kotlin صِرف) | `ColorTokens/TypeTokens/ShapeTokens/SpaceTokens/ThemeSnapshot` · `ColorRole` · `ThemeStore` · `ThemeCss` |
| `ThemeEngine.kt` | `Theme.tokens()` · `refresh/install/bind/textColor/background` |
| `Theme.kt` | `Themes.current()` مصدر الألوان الوحيد · `MeeRes` · `Design` · `setBrowserAccent` بينادي `refresh()` |
| `JoyTokens.kt` | `JT` ألوان/مسافات/أنصاف/مدد |
| `Ui.kt` | `text/card/input/button` مربوطين · `buttonBg` |
| `Glass.kt` | `GAlert` مربوط · `Glass.restyle` · `GDialog` |
| `JoyApp.kt` | `ThemeEngine.install` |
| `app/kt_manifest.txt` | أي ملف kt جديد يتضاف فيه |

**الحالة التفاعلية:** `refresh()` (على الخيط الرئيسي) بيبني snapshot و`ThemeStore.publish` بيبلّغ المشتركين لو اتغيّر بس. المشغّلات للتبليغ: `setBrowserAccent` · ملف SharedPreferences `newtube_theme` (ThemeMode) · `onConfigurationChanged` للتطبيق.
**الاشتراك:** `bind(view){ snapshot -> }` بيشترك وقت attach ويلغي وقت detach. `textColor/background` بيغيّروا بس القيمة اللي هم حطّوها.
**Native:** Views عبر `Ui` و`GAlert`. **WebView:** `ThemeCss.vars/script` جاهزين **ومش متوصلين**. **Compose** (`clint`, `nvplayer`, `skipii`): مفيش Adapter؛ `clint` مايشوفش كلاسات `app`، فالنواة لازم تتنقل لموديول مشترك. ربط المتصفح الموجود: `JoyHost.setAppAccent/appAccent/setAppMode` (`JoyApp.kt`).
**مصادر قديمة لسه منفصلة:** `MaterialTheme/ClintThemeResolver` · موارد XML و`MeeRes` · `Glass/MtGlass/MeeGlass` · `MtSkin/YtSkin` · `TvSkins*`/`TvTokens` · ألوان ثابتة (شوف الحصر).

## C. اللي خلص
- `ae7d75ea`: `tools/theme_audit.py` (report · baseline · check)، `dev-tests/theme_baseline.json`، ملفات `docs/THEME_*`.
- `cff50ed4`: `ThemeCore.kt`+`ThemeEngine.kt` (جداد) · `Ui.kt` · `Glass.kt` · `Theme.kt` · `JoyApp.kt` · `kt_manifest.txt` · `dev-tests/theme/ThemeCoreTest.kt`.

## D. الباقي (بالترتيب)
1. **طريقة تغيير تظهر للمستخدم** (شوف E1) وتجربة `cff50ed4` على جهاز.
2. باقي `Ui`: switch/slider/chips/`sheet`، و`view` اللي بيتبعت لـ`GAlert`، و`JbHero`.
3. شيل `act.recreate()` من `AppearanceUi` (سطور `onClose`) بعد ما شاشتها تبقى مربوطة كلها.
4. فاتح/داكن من غير recreate: محتاج كل شاشة مربوطة الأول، وبعدها `uiMode` في `configChanges`.
5. نقل النواة لموديول مشترك + Adapter لـCompose، وربط `ThemeCss` بالـWebViews.
6. باني موحد لباقي النوافذ · نقل الألوان الثابتة (app ← clint ← nvplayer ← skipii) · إشعارات/ويدجت/XML.
7. استخدام `SpaceTokens` و`TypeTokens/ShapeTokens` بره `GAlert`.
8. الحركة مع `Motion.kt/Anim.kt` (بتوع جلسة تانية) · فحوصات إضافية وتوصيل `theme_audit.py check` في البوابات · تنظيف القديم.

## E. مشاكل وقيود معروفة
1. **تغيير لون التمييز من «شكل المشغّل» مش متاح:** `accentBody` بترجع «الشكل الحالي مالوش لون مختار» لأن `Design.cur()=NEO` و`isNew()` = MATERIAL بس، و`accIdx()` بيرجع 0. المسار الشغّال الوحيد المعروف: ثيمات المتصفح ← `JoyHost.accentChanged` ← `setBrowserAccent`. (اتعرف من قراية الكود، ما اتجرّبش.) وده معناه إن نافذة `GAlert` غالبًا مش هتبقى مفتوحة وقت التغيير.
2. فاتح/داكن: AppCompat بيعيد بناء الشاشات.
3. لو شاشة غيّرت خلفية عنصر بنفسها، `background()` بيبطّل يحدّثه (مقصود).
4. `ColorRole.match` بالقيمة: لو لونين متساويين (الفاتح: accent=muted) بيكسب الأسبق.
5. `ThemeStore` مش thread-safe؛ الربط على الخيط الرئيسي بس.
6. `bind` بينادي `Themes.current()` مع كل attach: الأداء ما اتقاسش.
7. خلفيات أيقونات اختيار multi متحدّثة، لكن أيقونة رأس النافذة لأ.
8. `check_glass_owner` بيحذّر (69 > 64) و`check_feature_wiring` فيه أخطاء تكرار دوال؛ الأغلب قديمين (ما اتقارنوش مع `main` للفرع ده).
9. أرقام `THEME_COVERAGE.md` فحص نصّي مش دليل تشغيل، ومابيغطيش ديناميكية المكونات.

## F. الخطوة الجاية بالظبط
1. علي يجرّب APK `ff133f5e`: إعدادات ← المشغّل ← «🎨 شكل المشغّل» ← «🎨 لون البرنامج»؛ يختار لون، يقفل، يقفل البرنامج ويفتحه، ويتأكد إن اللون محفوظ والصفحة والمشغّل زي ما هم.
2. `Ui.chips/switchRow/slider/sheet` بنفس نمط `ThemeEngine.background/textColor`.
3. بعدها: فاتح/داكن/النظام ← WebView (`ThemeCss`) ← المتصفح ويوتيوب ← المشغّلات ← التلفزيون ← النوافذ ← الخط والأشكال والمسافات ← الحركة.

## G. قواعد الأمان
- **مفيش push على `main`**، ولا دمج `theme-engine` في `work` من غير إذن علي (أي حاجة في `work` بتروح `main` مع أول `ship`، ومنه ريليز للمستخدم).
- جلسة تانية شغالة على `work` (الأنيميشن): ماتلمسش `Motion.kt`, `Anim.kt`, `JoyFx.kt`, ومدد الحركة؛ وافحص `git log` قبل لمس `Ui/Glass/Theme`.
- مفيش `Theme(...)` بره `Theme.kt`. ألوان الفيديو والترجمة وفوق الفيديو تفضل مستقلة. اقرا `docs/PANIC_RULES.md` لو بتسجّل أي أثر.
- ماتحطش توكن في أي ملف.
