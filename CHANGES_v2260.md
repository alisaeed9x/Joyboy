# Joyboy v2260 — مشغّل مصغّر للتلفزيون، وشيل زرارين قدام (فوق v2259)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- وإنت متوصل بالتلفزيون وفيه فيديو أو موسيقى، بيظهر مشغّل زجاجي فوق الشريط اللي تحت: العنوان، التقديم بالدوس أو السحب، تشغيل وإيقاف، السابق والتالي، صوت التلفزيون والكتم، وتكبير يفتح الريموت.

## 🗑️ اتشال
- زرار ▶ اللي كان على حرف الشاشة.
- زرار الإعدادات الصغير العايم في الميديا (الإعدادات لسه من ⚙️ اللي فوق).

## ⚠️ خد بالك
- جرّب مكانه في الفيديوهات والموسيقى والمتصفح ويوتيوب، وفيديو من الموبايل ومن التلفزيون.
- سلايدر الصوت بيغيّر صوت التلفزيون نفسه. مفيش صورة غلاف ولا مؤشر تحميل لأن التلفزيون مابيبعتهمش.
- تشغيل الموبايل نفسه لسه مش داخل في المشغّل ده.

<details><summary>التفاصيل التقنية</summary>
TvMiniBar.kt وTvMiniCard.kt (جداد). PageGear اتمسح من PageSettings.kt. كبسولة وcapTab اتمسحوا من TvModeFab.kt.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2260.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaSwitch.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtGlassView.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PageSettings.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvMiniBar.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvMiniCard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvModeFab.kt
✏️ عدّل:   docs/OPEN.md
➕ أضاف:  docs/refs/mini-player/design.jpg
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2259-run703` (للرجوع: Actions ← Rollback)
