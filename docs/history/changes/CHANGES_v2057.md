# Joyboy v2057 — الشريطين مابقوش يظهروا فوق فيديو الموقع (فوق v2056)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لما فيديو في موقع داخل المتصفح يتفتح ملء الشاشة، كان شريط أدوات المتصفح وشريط Joyboy بيفضلوا ظاهرين فوق الفيديو. دلوقتي بيختفوا أول ما الفيديو يدخل ملء الشاشة، ويرجعوا لوحدهم لما تخرج منه.

<details><summary>التفاصيل التقنية</summary>

- `JoyHost.kt`: `fullscreenHook` + `setFullscreen(on)` بيتركّبوا في `wrap` ويخفوا/يظهروا الشريطين والزرار العايم.
- `MainFullscreenDelegate.kt` (دخول وخروج ملء الشاشة) و`MainVideoDelegate.kt` (`enterVideoTakeover`): نداء `JoyHost.setFullscreen` جنب `uiState.isFullscreen`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2057.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainFullscreenDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainVideoDelegate.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2056-run497` (للرجوع: Actions ← Rollback)
