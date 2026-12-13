# Joyboy v1918 — أزرار المتصفح مدموجة + أزرار Joyboy على مشغّل المتصفح

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- زرار «المزيد» في المتصفح كان بيفتح الصفحة ورا المتصفح، دلوقتي بيفتح فوقه. نفس الحاجة لزرار الداتا.
- شريط التقدّم في مشغّل المتصفح بقى بيمشي من الشمال لليمين (كان معكوس).
- زرار الداتا اللي تحت مكتوب عليه كلمة «الداتا» جنب الرقم.

## ✨ جديد
- الزراير العايمة بقت اتنين: 🚨 الأساسي وسهم ▲. السهم بيفتح ويقفل باقي الزراير (▶ 📺 🛡 والصياد).
- مشغّل المتصفح (لما تدوس ملء الشاشة على الفيديو) عليه دلوقتي 🌐 ترجمة حية و«▶ Joyboy». الأزرار دي بتظهر وتختفي مع شريط التحكم.
- الترجمة الحية بتلقط صوت الجهاز (فيه صوت الفيديو اللي شغّال في المتصفح) وبتعرض الترجمة في شريط عايم.
- فيديو اللايف: زرار ▶ بقى يشغّله على عنصر الفيديو بتاع الصفحة نفسه (بمشغّل المتصفح) بدل مشغّل Joyboy اللي كان بيفشل فيه.

- لما التشغيل يفشل، اللوج بيكتب السبب بالتفصيل: كود الخطأ، نوع الرابط (HLS/TS/لايف)، وردّ السيرفر (رقم HTTP ونوع المحتوى) لو فيه. من غير توكن أو باراميترات الرابط.

## 🗑️ اتشال
- كبسولة الداتا العايمة (الميجات وعدّاد الإعلانات) اتشالت من المتصفح.

## ⚠️ خد بالك
- الترجمة الحية بتطلب أذن التسجيل والعرض فوق التطبيقات ومشاركة الشاشة أول مرة، ولها تأخير حوالي ١٠ ثواني.
- أي مشكلة في اللايف لسه ممكن تكون من الموقع نفسه؛ جرّب ملء الشاشة على الفيديو مباشرة.

<details><summary>التفاصيل التقنية</summary>

- JoyBrowserActions.kt: joyExpanded + سهم، شيل usage capsule، لايف → enterVideoTakeover، JoyFullscreenPlay مخفي لما takeover شغّال.
- MainScreen.kt: MediaCaptureFab ظاهر بس لما joyExpanded.
- VideoPlayerOverlay.kt: PlayerSeekBar بيلفّ PlayerSeekBarImpl في LayoutDirection.Ltr؛ أزرار 🌐 و▶ Joyboy.
- BrowserHandoffs.kt/ClintDownloadBridge.kt: Host.liveTranslate يشغّل LiveRequestActivity.
- JoyboyBrowserBar.kt: BottomNav بياخد أكتيفيتي المتصفح؛ BottomNav.kt: تسمية «الداتا».
- Player.kt: failWhy(e) بيتنادى من onPlayerError.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1918.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ClintDownloadBridge.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/JoyBrowserActions.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainScreen.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/video/VideoPlayerOverlay.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/BrowserHandoffs.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1917-run429` (للرجوع: Actions ← Rollback)
