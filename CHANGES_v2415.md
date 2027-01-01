# Joyboy v2415 — زرار التلفزيون بعد الفصل (فوق v2414)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- كنت تدوس على زرار التلفزيون وهو مفصول فيفتح الريموت → بقى يحاول يوصل الأول، ولو ما قدرش يقولك «التلفزيون مش متصل» وتختار تدوّر تاني أو تخرج.
- الموبايل كان ممكن يفضل كاتب «متصل» وهو مفصول → بقى يتأكد أول ما تفتح البرنامج ولما تدوس الزرار.

## ⚠️ خد بالك
- لو خرجت من برنامج التلفزيون وهو لسه شغّال في الخلفية، الموبايل هيفضل متصل.

<details><summary>التفاصيل التقنية</summary>
TvModeFab.railTap · RemoteClient.verify
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2399.md
➕ أضاف:  CHANGES_v2400.md
➕ أضاف:  CHANGES_v2401.md
➕ أضاف:  CHANGES_v2402.md
➕ أضاف:  CHANGES_v2403.md
➕ أضاف:  CHANGES_v2404.md
➕ أضاف:  CHANGES_v2405.md
➕ أضاف:  CHANGES_v2406.md
➕ أضاف:  CHANGES_v2407.md
➕ أضاف:  CHANGES_v2408.md
➕ أضاف:  CHANGES_v2409.md
➕ أضاف:  CHANGES_v2410.md
➕ أضاف:  CHANGES_v2411.md
➕ أضاف:  CHANGES_v2412.md
➕ أضاف:  CHANGES_v2413.md
➕ أضاف:  CHANGES_v2414.md
➕ أضاف:  CHANGES_v2415.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/AndroidManifest.xml
➕ أضاف:  app/src/main/java/com/tttt/subtitler/ArtPick.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Poster.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvConn.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvHome.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvLinkFg.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvMiniPlay.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvModeFab.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvNotify.kt
➕ أضاف:  app/src/test/java/devtests/artpicktest/ArtPickTest.kt
➕ أضاف:  app/src/test/java/devtests/tvconntest/TvConnTest.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2398-run803` (للرجوع: Actions ← Rollback)
