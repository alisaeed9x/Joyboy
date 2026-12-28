# Joyboy v2286 — المتصفح أنضف وإصلاح السجل والتحميل والنت (فوق v2285)

> **ما اتجرّبش على جهاز.**

## 🐞 اتصلح
- الدوس على موقع في سجل المتصفح (أو في الإشارات المرجعية) كان بيعمل كراش → بقى يفتحه في المتصفح.
- زرار «التحميل» من جوه شاشة السجل ما كانش بيعمل حاجة → بقى يقفل السجل ويفتح التحميل.
- صفحة التحميل كان الشريط السفلي فيها شكله مختلف → بقى نفس مقاسه في باقي الصفحات.
- زرار «النت» كان بيغطّي الشريط → صفحته بقت تطلع من فوق الشريط، ودوسة برّه تقفلها.

## ✨ جديد
- خانة البحث واللينك في المتصفح رجعت فوق.

## 🗑️ اتشال
- صف أدوات المتصفح القديم. الأساسيات في القايمة اللي بتطلع من زرار «المتصفح».
- معاه اتشالت من الشريط: رجوع، قدّام، التقاط، خفي، تحديث، إعدادات، خروج، وترتيب الأزرار.

<details><summary>التفاصيل التقنية</summary>
JoyHost.wrap (+migrateAddrTop)، MainUiDelegate، HistoryActivity، BookmarksActivity (setClass)، DownloadsActivity، JoyboyBrowserBar، BottomNav.onDl، HistRails، NetStatsUi.show(anchor).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2286.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HistRails.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetStatsUi.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/bookmarks/BookmarksActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainUiDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/history/HistoryActivity.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2285-run728` (للرجوع: Actions ← Rollback)
