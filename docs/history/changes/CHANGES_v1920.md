# Joyboy v1920 — مانع البوب-أب في المتصفح

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- زرار 🚫 جنب 🛡 (بيظهر ويختفي بالسهم). بيشغّل ويقفل مانع البوب-أب. شغّال افتراضيًا.
- لما يشتغل، أي نافذة منبثقة بتتفتح من الصفحة من غير ما تدوس أنت بتتمنع. لو ضغطت أنت على لينك بيتفتح عادي.

<details><summary>التفاصيل التقنية</summary>

- ClintWebChromeClient.onCreateWindow: لو !isUserGesture والمانع شغّال يرجّع false. Host.popupBlockOn/togglePopupBlock بمفتاح web_popupblock.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1920.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ClintDownloadBridge.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/JoyBrowserActions.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/BrowserHandoffs.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebChromeClient.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1919-run431` (للرجوع: Actions ← Rollback)
