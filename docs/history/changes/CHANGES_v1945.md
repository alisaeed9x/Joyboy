# Joyboy v1945 — مانع إعلانات قوي · مانع نوافذ منبثقة · التلفزيون · دمج يوتيوب أقوى (فوق v1944)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- **مانع الإعلانات**: أول ما تفتح المتصفح بيجهّز نفسه لوحده: بيفعّل كل القوايم الجاهزة ويضيف قوايم أقوى (uBlock annoyances · resource abuse · mobile · HaGeZi Pro) وينزّلها ويجمّعها. المحرك نفسه (Brave adblock-rust) بيدعم الـcosmetic والـscriptlets.
- **مانع النوافذ المنبثقة**: نوافذ من غير لمسة منك بتتمنع بصمت، وسكربت JS بيمنع `window.open` من غير ضغطة حقيقية، وبيشيل الطبقات الشفافة الخادعة اللي بتفتح إعلانات لما تدوس في أي حتة. عدّاد أحمر بعدد اللي اتمنع.
- **شريط المتصفح** بقى بيتزحلق وفيه أزرار تفتح وتقفل: 🛡 **مانع الإعلانات** و🚫 **مانع النوافذ المنبثقة** (بيتلوّنوا لما يبقوا شغّالين) + 📺 **التلفزيون**.
- **التلفزيون**: لما «وضع التلفزيون» شغّال، تشغيل الفيديو من المتصفح (وتكبير الفيديو) بيفتحه في **مشغّل التلفزيون مباشرة** بدل المشغّل المحلي.

## 🐞 اتصلح
- دمج الصورة والصوت (يوتيوب) بقى بيشتغل كمان لو التحميل في مجلد مخصّص، ولو الدمج فشل بيظهر تنبيه واضح بدل ما الملفين يفضلوا من غير ما تعرف.

## ⚠️ خد بالك
- أول تجهيز للمانع بينزّل قوايم كبيرة (HaGeZi Pro لوحدها ~5MB) فاستنى لحد ما يظهر «مانع الإعلانات شغّال وجاهز». لو النت قطع هيحاول تاني في الفتحة الجاية.
- لو موقع اتكسر بسبب المانع: دوس 🛡 أو 🚫 تقفله.
- مفيش حاجة بتعمل «مزامنة صفحة المتصفح على متصفح التلفزيون» في الكود الحالي (CoSurf مش متوصّل)؛ لو لسه بتلاقيها عندك، ابعتلي إيه الزرار بالظبط.

<details><summary>التفاصيل التقنية</summary>

- `JoyShield` (quiver): `setup` ← `FilterListDatabase.ensureStrongPreset` + `FilterListDownloader` + `QuiverGuardAutoUpdater.recompile` (بقت internal) ثم `quiver_guard_enabled=true`؛ أعلام: `joy_shield_setup_v1` · `joy_popup_shield`.
- `joy_popup_shield.js` (document-start) + `JoyPopupBridge` (`__joyPs`)؛ `ClintWebChromeClient.onCreateWindow` بيرفض من غير gesture.
- `JoyHost.tvPlay` ← `PlayTarget.force` (JoyApp)؛ `playStream` بيجرّبه قبل فتح PlayerActivity.
- `JoyDl.mergeAv`: `localOf` بينسخ ملفات SAF للكاش، والنتيجة بتتكتب على uri الفيديو.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   CHANGES_v1944.md
➕ أضاف:  CHANGES_v1945.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
➕ أضاف:  clint/src/main/assets/JavaScript/joy_popup_shield.js
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
➕ أضاف:  clint/src/main/java/com/jhaiian/clint/browser/delegates/MainJoyShieldDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainWebViewDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebChromeClient.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/quiver/FilterListDatabase.kt
➕ أضاف:  clint/src/main/java/com/jhaiian/clint/quiver/JoyShield.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/quiver/QuiverGuardAutoUpdater.kt
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1944-run455` (للرجوع: Actions ← Rollback)
