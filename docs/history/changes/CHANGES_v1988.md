# Joyboy v1988 — شريط واحد عايم في كل الشاشات من غير خلفية وراه (فوق v1987)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **ميديا · يوتيوب**: الشريط رجع عايم فوق الصفحة بدل صف وراه خلفية سودا/بيضا (كان اتقفل مع قفل البلور في v1979).
- **التنزيلات**: الشريط كان مقصوص من تحت، وبقى عايم فوق القايمة والزراير مرفوعة فوقه.
- **المتصفح**: الشريط كان نازل تحت مساحة شريط النظام، وبقى على نفس مستوى الباقي.
- **السجل · العناية · الريموت · ريل يوتيوب**: نفس الكبسولة ونفس الهوامش.

## 📏 المقاسات
كبسولة شبه شفافة من غير أي بلور · ارتفاع 56 · جنب 12 · تحت 6.

<details><summary>التفاصيل التقنية</summary>

- `MeeGlass.bar` بقت `FrameLayout` عادي (مش `GlassView`) · `MtFloat.eligible` مابقاش معتمد على `MtGlass.on()`.
- `Main.floatNav = MtFloat.eligible` · `JoyHost.wrap` بيضيف inset شريط النظام.
- `LocalBottomBarInset` لقوايم وزراير التنزيلات.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1988.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CareKit.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ControllerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HistRails.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtGlassView.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NavSnap.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsLibrary.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsQueue.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsScreen.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1987-run467` (للرجوع: Actions ← Rollback)
