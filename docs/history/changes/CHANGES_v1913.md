# Joyboy v1913 — اتجاه الشاشة وأزرار المتصفح

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الفيديو الطولي اللي بتفتحه من زرار التشغيل أو من سجل المشاهدة بقى يفتح طولي من أول لحظة، مش بيفتح عرضي وبعدين يلف.
- تكبير يوتيوب قبل ما الفيديو يظهر مابقاش ياخد اتجاه الفيديو اللي كان قبله.
- شريط المتصفح وشريط السجل بقوا نفس الشريط العايم الزجاجي بتاع باقي الصفحات.
- صفحة الموقع في المتصفح بقت تكمّل تحت الشريط العايم زي باقي التبويبات.

## ✨ جديد
- **▶ افتح الفيديو:** يشغّل فيديو الصفحة في مشغّل Joyboy. لو التلفزيون متصل بيسألك تشغّله فين. ولو مش لاقي فيديو بيقولك السبب.
- **▶ في ملء شاشة الموقع:** الزرار بقى بيظهر كمان وإنت في ملء الشاشة، وبيوقّف فيديو الصفحة لما يفتح المشغّل.
- **🚨 طوارئ:** بيغطّي الصفحة فورًا. بعد ٥ ثواني من غير ما تدوس «تراجع» بيقفل كل التبويبات ويمسح سجل المشاهدة. سجل التلفزيون بيتمسح بس لو وضع التلفزيون أو المرآة شغالين.
- **📺 مرآة المتصفح:** بتظهر لما التلفزيون يكون متصل، وبتعرض المتصفح عليه.
- **كبسولة 📊 🛡:** بتوريك استهلاك التطبيق من ساعة ما فتحته وعدد الإعلانات المحجوبة، والضغط عليها يفتح شاشة الداتا.
- **قايمة ⋮ في المتصفح:** اتضاف فيها ثلاث بنود احتياطية بنفس الأزرار العايمة: افتح الفيديو في مشغّل Joyboy، مرآة المتصفح على التلفزيون (بتظهر لما التلفزيون متصل)، وطوارئ.

## 🗑️ اتشال
- روابط التبرع والتواصل والتطبيقات التانية الخاصة بمطوّر المتصفح من صفحة «حول».

## ⚠️ خد بالك
- ما اتجرّبش على جهاز: جرّب الأزرار الأربعة، والفيديو الطولي من السجل، وزرار ▶ في ملء الشاشة.
- لسه ما اتعملش من خطة المتصفح الكبيرة: مسح المكرر، DASH، ونقل الإعدادات.

<details><summary>التفاصيل التقنية</summary>

- JoyActions.Host (BrowserHandoffs.kt) ← ClintDownloadBridge.installActions. أزرار عايمة: JoyBrowserActions.kt؛ نقاط الدخول المشتركة: joyPlayPageVideo / joyStartPanic / joyToggleMirror (نفس الاختيار pendingChoice).
- BrowserMenuActions: onJoyPlay / onJoyPanic / onJoyMirror، وبتتضاف لـlist في BrowserMenuContent (مش في معاينة التخصيص).
- JoyFullscreenPlay بعد طبقة ملء الشاشة في MainScreen.
- Player: localShapeIsLand + DeviceUi.forcesLandscape · YtPlayerKit.playPick بيصفّر vw/vh · MtFloat.capsule.
- المالك: JoyActions (قرار الأزرار) · لا تغيير في مالكي الترجمة. kt_manifest: مفيش ملف app/ جديد.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1913.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ClintDownloadBridge.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HistRails.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtGlassView.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtWatch.kt
➕ أضاف:  clint/src/main/java/com/jhaiian/clint/browser/JoyBrowserActions.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainScreen.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/menu/MainMenuDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/menu/MenuComposables.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/BrowserHandoffs.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebView.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebViewClient.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/settings/about/AboutScreen.kt
✏️ عدّل:   clint/src/main/res/values-ar/strings.xml
✏️ عدّل:   clint/src/main/res/values-de/strings.xml
✏️ عدّل:   clint/src/main/res/values-es/strings.xml
✏️ عدّل:   clint/src/main/res/values-fil/strings.xml
✏️ عدّل:   clint/src/main/res/values-fr/strings.xml
✏️ عدّل:   clint/src/main/res/values-hi/strings.xml
✏️ عدّل:   clint/src/main/res/values-in/strings.xml
✏️ عدّل:   clint/src/main/res/values-pt-rBR/strings.xml
✏️ عدّل:   clint/src/main/res/values-ru/strings.xml
✏️ عدّل:   clint/src/main/res/values-vi/strings.xml
✏️ عدّل:   clint/src/main/res/values-zh-rCN/strings.xml
✏️ عدّل:   clint/src/main/res/values/strings.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1912-run424` (للرجوع: Actions ← Rollback)
