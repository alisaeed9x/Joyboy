# محرك التصميم الحي

- المصدر: `Themes.current()` في `Theme.kt` (الألوان). `ThemeCore.kt` رموز اللون/الخط/الشكل/المسافات + `ThemeStore` (Kotlin صِرف) + `ThemeCss`.
- `ThemeEngine.kt`: `refresh()` · `bind(view){}` · `textColor` · `background`. بيتبلّغ من `Themes.setBrowserAccent`، ملف `newtube_theme`، وتغيير إعدادات النظام.
- متوصل: `Ui.text/card/input/button` و`GAlert` (اللوح، النصوص، القوايم، الأزرار).
- مش متوصل: خلفية سويتش/سلايدر/chips · `view` اللي المنادي بيبعته جوه GAlert · أيقونة رأس النافذة · Ui.sheet · الصفحات اللي بترسم بنفسها · Compose (محتاج النواة تتنقل لموديول مشترك) · XML · WebView.
- رموز الخط/الشكل مستخدمة في `GAlert` بس. المسافات متعرّفة ولسه مش مستخدمة.
- فاتح/داكن: AppCompat لسه بيعيد بناء الشاشات (`uiMode` مش في configChanges). التحديث من غير إعادة بناء متوقع للون التمييز بس.
- **تنبيه:** اختيار لون التمييز في «شكل المشغّل» مش بيظهر في نيو؛ المسار الوحيد المعروف ثيمات المتصفح. الاستكمال في `THEME_HANDOFF.md`.
