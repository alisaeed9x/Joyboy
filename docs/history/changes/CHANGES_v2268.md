# Joyboy v2268 — علامة التحميل بتلف من الأول على التلفزيون (فوق v2267)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- علامة التحميل على التلفزيون كانت بتقف وقت فتح البرنامج → الصورة تظهر الأول وعلامة التحميل تلف، والرئيسية تتبني وراها.

## ⚠️ خد بالك
- جرّب تفتح البرنامج على التلفزيون، وكمان وهو الشاشة الرئيسية بعد ما تقفل التلفزيون وتفتحه.

<details><summary>التفاصيل التقنية</summary>
joy_spin (AnimatedVector على RenderThread). TvActivity.onCreate بيأجّل showHome لبعد أول فريم. SplashArt.ready/afterFirstFrame.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2268.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SplashArt.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvHome.kt
➕ أضاف:  app/src/main/res/animator/joy_spin_rot.xml
➕ أضاف:  app/src/main/res/drawable/joy_spin.xml
➕ أضاف:  app/src/main/res/drawable/joy_spin_vec.xml
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2267-run711` (للرجوع: Actions ← Rollback)
