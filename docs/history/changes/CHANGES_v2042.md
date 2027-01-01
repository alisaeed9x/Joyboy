# Joyboy v2042 — تقطيع بيزيد مع الوقت ومكان المشاهدة الغلط (فوق v2041)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- كل فيديو يوتيوب بيتقفل أو يتصغّر كان بيسيب وراه شغل في الخلفية → بيقف دلوقتي، والمفروض التقطيع اللي بيزيد مع الوقت يقل.
- «أكمل المشاهدة» كان ممكن يرجع لمكان قديم → بقى بيحفظ مكان المشغّل المصغّر نفسه.
- شريط أدوات المتصفح كان بيشتغل وهو مستخبي → بقى بيقف.
- سجل المشاهدة وسجل فيديوهات المواقع بقوا أخف على الواجهة.

<details><summary>التفاصيل التقنية</summary>
YtWatchPage.dispose من PlayerActivity.onDestroy · YtDock.saveProg · JoyboyBrowserBar.tick · WebVideos cache · YtHistory.add على خيط خلفي · CodeTrace: رسالة التجمّد
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2042.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CodeTrace.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/WebVideos.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YoutubeUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtWatch.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2041-run484` (للرجوع: Actions ← Rollback)
