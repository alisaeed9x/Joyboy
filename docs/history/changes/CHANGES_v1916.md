# Joyboy v1916 — زرار 🛡 مانع الإعلانات

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- زرار 🛡 جديد في المتصفح بين زرار ▶ وزرار 🚨. أخضر = مانع الإعلانات شغّال، رمادي = مقفول. دوسة واحدة تقلبه وتحمّل الصفحة تاني، فالمواقع اللي بتطلب منك تقفل مانع الإعلانات تشتغل، وترجّعه بدوسة تانية.
- حالة الزرار بتتحفظ، فتفضل زي ما سبتها بعد ما تقفل التطبيق.

## ⚠️ خد بالك
- الزرار بيقلب مانع الإعلانات بتاع Joyboy (قايمة الإعلانات والنوافذ المنبثقة). مانع المتصفح الأصلي (Quiver Guard) ما اتلمسش، فلو موقع لسه بيشتكي بعد ما تقفل الزرار قولي.

<details><summary>التفاصيل التقنية</summary>

- JoyActions.Host: adBlockOn / toggleAdBlock. المالك: ClintDownloadBridge (مفتاح Cfg «web_adblock»، الافتراضي شغّال) — AdHandoff.blocker بيرجع false لما يتقفل.
- JoyBrowserActions: Dot «🛡» قبل 🚨، بعد القلب webView.reload().
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1916.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ClintDownloadBridge.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/JoyBrowserActions.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/BrowserHandoffs.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1915-run427` (للرجوع: Actions ← Rollback)
