# Joyboy v1944 — شريط أدوات المتصفح (فوق شريط Joyboy) (فوق v1943)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- جوه المتصفح ظهر **شريط أدوات خاص بالمتصفح** بنفس ستايل الشريط الأساسي، فوق شريط الميديا/يوتيوب على طول.
- الأزرار: 🎞 **التقاط الفيديوهات** (بعدّاد أحمر بعدد الفيديوهات الملقوطة) · 🚨 **الطوارئ** الأحمر · ◀ **رجوع** · ▶ **قدّام** · 🔄 **تحديث** · 🕶 **المتصفح الخفي** · 🖥 **نسخة الديسكتوب** · 🔍 **بحث في الصفحة** · ⏻ **خروج من البرنامج** (بتأكيد).
- رجوع وقدّام بيبهتوا لما مفيش صفحة، والخفي والديسكتوب بيتلوّنوا لما يبقوا شغّالين.
- زرار الطوارئ العايم القديم اتشال لأنه بقى جوه الشريط.

## ⚠️ خد بالك
- الشريط بيظهر في المتصفح بس (مش في تطبيقات الويب).
- الخروج بيقفل Joyboy بالكامل بعد تأكيد.

<details><summary>التفاصيل التقنية</summary>

- `JoyHost.BrowserOps` + `JoyHost.browserBar` + `wrap(act, content, ops, panic)`؛ التنفيذ في `MainActivity.browserOps()` (`mountMediaCaptureDialog` · `navGoBack/Forward` · `switchToTabMode` · `toggleDesktopMode` · `openFind` · `ClintExit.run`).
- `JoyboyBrowserBar.buildBrowser`: صف أزرار متساوي العرض، تحديث الحالة كل 700ms وهو متصل بالشاشة.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1944.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1943-run454` (للرجوع: Actions ← Rollback)
