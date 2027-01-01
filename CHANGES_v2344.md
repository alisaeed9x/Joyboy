# Joyboy v2344 — التحميل مايقفش في نص الفيديو على التلفزيون (فوق v2343)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- فيديو يوتيوب أو المتصفح على التلفزيون كان بيحمّل جزء في الأول وبعدين يقف → بقى يكمّل تحميل أول بأول وانت بتتفرج.
- لو الاتصال وقع في النص بيتفتح تاني لوحده من نفس المكان.
- لو التحميل وقف خالص 15 ثانية بيعيد فتحه لوحده، من غير ما تقدّم 10 ثواني بإيدك.

## ⚠️ خد بالك
- جرّب فيديو طويل على التلفزيون. لو وقف تاني ابعت اللوج.

<details><summary>التفاصيل التقنية</summary>
CastCache.kt (YtChunkDataSource.reopen · NetCache.loadControl) · VideoStallWatch.kt
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2339.md
➕ أضاف:  CHANGES_v2340.md
➕ أضاف:  CHANGES_v2341.md
➕ أضاف:  CHANGES_v2342.md
➕ أضاف:  CHANGES_v2343.md
➕ أضاف:  CHANGES_v2344.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CastCache.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/GhCi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NeoLinkBubble.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NeoPlayer.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPad.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvMiniCard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Upd.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/UpdNeo.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/UpdPage.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/UpdateSheet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VideoStallWatch.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtNp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtShortsNeo.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtWatch.kt
✏️ عدّل:   docs/OPEN.md
✏️ عدّل:   docs/REMAINING.md
➕ أضاف:  docs/refs/redesign/update-center-v1.html
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2338-run762` (للرجوع: Actions ← Rollback)
