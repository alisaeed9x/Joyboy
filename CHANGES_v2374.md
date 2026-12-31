# Joyboy v2374 — التلفزيون: التحديث والمتصفح والمشغّل والإعدادات (فوق v2373)

> **ما اتعملش compile على الجهاز ولا اتجرّب.**

## 🐞 اتصلح
- تحديث التلفزيون بقى يتنقل من الموبايل، والنت بس لو النقل فشل.
- الفيديوهات اللي من لينك ماكانتش بتفتح من جوه مشغّل التلفزيون.
- زرار الجودة بقى يكتب 480p / 720p بدل HD.
- «شاهد أيضاً» و«فيديوهات القناة» بقى ليهم مصدر احتياطي من غير حساب.
- «أكمل المشاهدة» مابيعرضش حاجة الموبايل غير وهو متصل.
- مفاتيح التلفزيون مابتتمسحش لو الموبايل بعت خانات فاضية.

## ✨ جديد
- «المتصفح» على التلفزيون بيطلب وصل الموبايل، ويفتح المتصفح على الموبايل.
- 🔧 بيفتح صفحة فيها الترجمة والتلفزيون بس، وجنبه 🎨 للمظهر، وفيه «الألوان والثيم».
- «اشتراكاتك» و«القناة» مابيظهروش غير لما يبقى ليهم لازمة.

## ⚠️ خد بالك
- فصل الموبايل مع قفل الشاشة: اتعملت محاولة، ومحتاجة تجربة.
- فتح المتصفح على الموبايل محتاج البرنامج مفتوح قدّامك.

<details><summary>التفاصيل التقنية</summary>
TvUpdate (الموبايل أولًا)، RemoteService mediaPlayback، مهلة النبضة ولوج التأخير، TvLink.keys، Player.onNewIntent (finish قبل startActivity)، TvRelated، TvBrowserGate، TvHome.showTvSettings.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2374.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/AndroidManifest.xml
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BrowserOpen.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerRail.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteService.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvBrowserGate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvHome.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvPlayerBar.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvRelated.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvUpdate.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2373-run785` (للرجوع: Actions ← Rollback)
