# Joyboy v2040 — المتصفح حي بين التبويبات + سكيلتون يوتيوب (فوق v2039)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- الدخول على المتصفح كان بيبنيه من الصفر كل مرة (لاج). دلوقتي لما تروح للميديا أو يوتيوب وترجع، نفس المتصفح بيترفع قدّام بدل ما يتقفل ويتبني تاني.
- قراءات كتير من القرص كانت بتحصل على الواجهة وقت فتح المتصفح ويوتيوب. بقت بتتحمّل في الخلفية بعد فتح البرنامج.

## ✨ جديد
- يوتيوب (الرئيسية والاشتراكات): مفيش عرض لفيديوهات من الجلسة القديمة. بيظهر السكيلتون الأصلي لحد ما الفيديوهات الجديدة توصل وبعدها تتعرض.

## ⚠️ خد بالك
- لو فتحت رابط من برنامج تاني والمتصفح مفتوح، ممكن يفتح نسخة متصفح تانية.
- جرّب: المتصفح ← ميديا ← المتصفح (لازم يرجع بنفس الصفحة بسرعة) · زرار الرجوع من المتصفح · فتح التطبيق من إشعار الموسيقى أو الودجت والمتصفح مفتوح · يوتيوب أول مرة (سكيلتون ثم الفيديوهات).
- فتح يوتيوب أول مرة هيبقى أبطأ شوية لأنه مستني الشبكة.

<details><summary>التفاصيل التقنية</summary>
launchMode: app MainActivity وclint browser.MainActivity بقوا singleTop (كانوا singleTask وبيمسحوا اللي فوقهم). openJoyboyBrowser وTabNav ومداخل MusicService/ClipOverlay/Widgets بقت بـREORDER_TO_FRONT. Prewarm بيحمّل كل shared_prefs وShortcutStore وBookmarkManager وProfileRepository وWebVideos وYtSnap في خيط خلفي. YtProUi: لقطة القرص (snap) متعطّلة، وmسارات homeStale/NpHomeStale في رئيسية يوتيوب اتشالت.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2040.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/AndroidManifest.xml
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BrowserOpen.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ClipOverlay.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Prewarm.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Widgets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
✏️ عدّل:   clint/src/main/AndroidManifest.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2039-run482` (للرجوع: Actions ← Rollback)
