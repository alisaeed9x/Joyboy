# Joyboy v2047 — شيل شاشة اللودنج + فتح أسرع (فوق v2046)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- البرنامج كان بيفضل ماسك شاشة صورة Joyboy لحد ٥ ثواني قبل ما الفيديوهات تظهر — دلوقتي بيفتح على الواجهة الحقيقية على طول.

## ✨ جديد
- فتح أسرع: الشاشة بتظهر من أول فريم من غير شاشة لودنج ولا ظهور تدريجي، والتجهيز المسبق (المتصفح · الشاشات) بقى بيحصل بعد ما الواجهة تظهر وهي فاضية، مش قبلها.
- النسخة اللي بتنزل من GitHub بقت «مش قابلة للـdebug» — ده بيخلّي أندرويد يشغّل الكود بسرعة أعلى ويستفيد من ملف التسخين المسبق، وبيقلّل حجم الـAPK شوية.

## 🗑️ اتشال
- شاشة اللودنج (صورة Joyboy) ونافذة البداية بصورة — النافذة دلوقتي لون سادة زي الثيم.

## ⚠️ خد بالك
- أندرويد ١٢+ بيرسم لوحده شاشة سبلاش فاضية لحظة الفتح؛ ده من النظام ومش بيتشال، بس اتظبطت تبقى بنفس لون الخلفية فمش بتبان.
- جرّب: فتح البرنامج من الأيقونة · فتحه من آخر المستخدمين · فتح المتصفح ويوتيوب أول مرة بعد الفتح.
- الحجم: اللي اتوفّر في الباتش ده قليل. أكبر حاجة لسه في الـAPK هي مكتبات Flutter بتاعة صفحة «السجل» (حوالي ١٣ ميجا من ٤٧) — القرار فيها ليك.

<details><summary>التفاصيل التقنية</summary>

- `Prewarm.splash()` اتشالت وبدلها `Prewarm.warm(act)`: تسخين WebView عند ١٫٢ث وCompose عند ١٫٨ث بـ`addIdleHandler` (يعني بعد ما الواجهة تفضى)، من غير `box` فوق الـdecorView. تجهيز يوتيوب فضل في `Main` (idle بعد ٣٫٥ث).
- `Main.onCreate`: `window.setBackgroundDrawable(ColorDrawable(th.bg))` دايمًا؛ وشيل فيد الـ١٦٠ms (`frame.alpha = 0 → 1`).
- `themes_splash.xml` (values + values-v31): `AppMainLaunch.windowBackground = splash_window_joy` (سادة). اتمسح `splash_window_main.xml` و`splash_joy_small.webp`.
- `app/build.gradle.kts`: `buildTypes.debug { isDebuggable = false }` — الـCI بيبني `assembleDebug` فكان الـAPK debuggable (ART بيعمل compile بخيارات debug ومن غير الـbaseline profile بكفاءته). R8/ABIs/`joyMinify` ما اتلمسوش.
- قياس الـAPK (build-1576، ٤٧٫١MB): dex ٢٢٫٩ · lib ١٦٫٥ (منها libflutter+libapp ≈١٣ — arm64 ٦٫٨ + v7a ٦٫٢) · خطوط ٢٫٣ · res ٢٫٠ · resources.arsc ١٫٥.
- الفحوصات: `check_manifest.sh` · `check_engine_boundaries.sh` · `no_gemini_build.sh` كلها rc=0.

</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2047.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Prewarm.kt
🗑️ حذف:   app/src/main/res/drawable-nodpi/splash_joy_small.webp
🗑️ حذف:   app/src/main/res/drawable/splash_window_main.xml
✏️ عدّل:   app/src/main/res/values-v31/themes_splash.xml
✏️ عدّل:   app/src/main/res/values/themes_splash.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2046-run487` (للرجوع: Actions ← Rollback)
