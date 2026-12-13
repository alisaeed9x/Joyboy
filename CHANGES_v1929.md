# Joyboy v1929 — تنضيف أزرار المشغّل والمتصفح + مانع بوب-أب أقوى + تشغيل في مشغّل المتصفح (فوق v1928)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- زرار 📺 اللي جوه المتصفح ونقل المتصفح للتلفزيون (وكان بيعمل كراش) اتشال من الزراير ومن قايمة ⋮.
- مانع البوب-أب (🚫) بقى أقوى: النوافذ والتحويلات اللي بتطلع من غير ضغطة منك بتتمنع، وروابط الإعلانات الشفافة اللي مغطية الفيديو مابتفتحش، وتحويلات الإعلانات بعد الضغطة بتتمنع كمان.
- محرك جي ترانس بقى يرفع الصوت بصيغة AAC دايمًا (أصغر وأسرع) حتى لو جودة الصوت العامة على «نورمال».

## ✨ جديد
- لوحة الفيديو الملتقط في المتصفح فيها زرار رابع: «🌐 تشغيل في مشغّل المتصفح» — بيشغّل الفيديو في مشغّل الفيديو بتاع المتصفح نفسه، مش مشغّل Joyboy ولا الخارجي. لو فيه أكتر من جودة بتختار الأول.

## 🗑️ اتشال
- من المشغّل: زرار 📜 اللوج وزرار ⚙ شكل الترجمة وزرار 📺 «كمّل على التلفزيون» اللي كانوا ظاهرين دايمًا على اليمين. اللوج واستوديو الترجمة لسه في القوايم.

## ⚠️ خد بالك
- لو موقع محتاج يحوّلك لموقع تاني (تسجيل دخول أو دفع أو لينك مختصر) واتمنع، اقفل 🚫 مؤقتًا.
- «تشغيل في مشغّل المتصفح» ممكن مايشتغلش مع الفيديوهات المحمية أو الـDASH، وساعتها جرّب مشغّل Joyboy.

<details><summary>التفاصيل التقنية</summary>

- Player.kt: اتشال subGear وlogFab وإنشاء tvBtn (الحراسات `::x.isInitialized` بتتخطّاهم).
- JoyBrowserActions.kt: اتشال Dot 📺 (المرآة). MenuComposables.kt: اتشال بند «مرآة المتصفح على التلفزيون».
- JoyPopGuard.hijack(view, target, gesture, redirect): الخروج لدومين تاني لازم gesture + لينك لنفس الدومين؛ التحويلات تعدّي 10 ثواني بس بعد تنقّل مسموح. نداءات ClintWebViewClient وClintWebChromeClient اتحدّثت.
- joy_popguard.js جديد (assets/JavaScript) بيتسجّل document-start في MainWebViewDelegate، وJoyPopFlag كجسر `__joyPop` بيقرا مفتاح web_popupblock: window.open مقفول لدومين تاني، وكليك اللينكات الشفافة/الكبيرة/المصطنعة بيتمنع.
- MediaCaptureDialog: onPlayInBrowser + browserPlayerHtml (صفحة <video> بـbaseURL صفحة الموقع)، والنداء في MainMediaCaptureDelegate.
- المالك الوحيد لقرار الترميز AudioEnc: ضفنا packAac (بيتخطّى NORMAL)، وGtransEngine.work بينادي عليه. مفيش نقطة قرار جديدة جنب العَرَض.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1929.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AudioEnc.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGtransPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  clint/src/main/assets/JavaScript/joy_popguard.js
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/JoyBrowserActions.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainMediaCaptureDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainWebViewDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/menu/MenuComposables.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebChromeClient.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebViewClient.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/JoyPopGuard.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1928-run439` (للرجوع: Actions ← Rollback)
