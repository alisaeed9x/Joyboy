# Joyboy v1947 — تشغيل فيديو المتصفح في Joyboy · قايمة التشغيل على الجودة · ترتيب الشريط (فوق v1946)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **تشغيل/ترجمة في Joyboy للفيديو الملقوط**: المشغّل بقى بيبعت للموقع نفس بيانات الطلب اللي المتصفح بيبعتها (كان بيبعت جزء منها بس، وده السبب الأرجح إن الموقع كان بيرفض).
- لينكات DASH اللي من غير امتداد بقت بتتعرف صح.

## ✨ جديد
- **التقاط الفيديو**: دوس على أي جودة تظهر القايمة: تشغيل في Joyboy · ترجمة في Joyboy · تشغيل في Lucky · تشغيل في مشغّل المتصفح · تنزيل (والتلات نقط لسه شغّالين).
- **شريط المتصفح من اليمين**: قدّام · التقاط · خفي · إعلانات · بوب أب · طوارئ · رجوع · والباقي.

## ⚠️ خد بالك
- Lucky برنامج منفصل؛ لو مش متثبّت هيقولك تنزّله.
- لو فيديو لسه مش بيشتغل في Joyboy: افتح 📜 اللوج وابعت سطور 🌐❌ و ❌.

<details><summary>التفاصيل التقنية</summary>

- `JoyHost.playMedia`: يمرّر `hdrs` (من `StreamRequestHeaders.buildMap` من غير Range وأخواتها) + `browserhdrs` + `dash`.
- `Player`: مايخترعش Origin لو الهيدرز جاية من المتصفح · `hlsAwareItem` يدعم MPD.
- `MediaCaptureRow/Dialog` + `MainMediaCaptureDelegate`: `onPlayBrowser` و`onPlayWithLucky`.
- `JoyboyBrowserBar.buildBrowser`: الترتيب + RTL.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1947.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainMediaCaptureDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureRow.kt
✏️ عدّل:   docs/HANDOFF.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1946-run457` (للرجوع: Actions ← Rollback)
