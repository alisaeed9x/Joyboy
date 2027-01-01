# Joyboy v1927 — مانع خطف الصفحة والإعلانات المنبثقة في المتصفح (فوق v1926)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لما تدوس على المشغّل والموقع يحاول يحوّلك لصفحة تانية، التحويل بيتمنع وتفضل مكانك.
- «افتح في كروم» وفتح المتجر من الإعلانات بيتمنع.
- النوافذ المنبثقة اللي بتطلع من ضغطة على أي حتة في الصفحة بتتمنع.

## ⚠️ خد بالك
- لو موقع محتاج يحوّلك لموقع تاني (دفع أو تسجيل دخول أو لينك مختصر) واتمنع، اقفل 🚫 مؤقتًا.

<details><summary>التفاصيل التقنية</summary>

- JoyPopGuard.kt جديد، ونداءاته في ClintWebViewClient.shouldOverrideUrlLoading وClintWebChromeClient.onCreateWindow. بيتبع مفتاح web_popupblock.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1927.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebChromeClient.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebViewClient.kt
➕ أضاف:  clint/src/main/java/com/jhaiian/clint/browser/webview/JoyPopGuard.kt
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1926-run437` (للرجوع: Actions ← Rollback)
