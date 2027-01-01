# Joyboy v2285 — قايمة منبثقة ليوتيوب والمتصفح (فوق v2284)

> **ما اتجرّبش على جهاز.**

## ✨ جديد
- وانت في يوتيوب، دوس على «يوتيوب» تحت: تطلع قايمة فيها الرئيسية · بحث · الاشتراكات · أنا. دوسة برّه أو على الزرار تاني تقفلها بحركة.
- وانت في المتصفح، دوس على «المتصفح»: طوارئ · بحث · تبويب · تلفزيون · مكتب · النوافذ · الإعلانات.
- أشكال اللودنج الستة بقت زراير بمعاينة متحركة في الإعدادات ← المشغّل.
- أيقونة «الاشتراكات» بقت شكل اشتراكات يوتيوب.

## 🗑️ اتشال
- الشريط الثابت اللي كان فوق الشريط السفلي في يوتيوب (بقى هو القايمة المنبثقة).

<details><summary>التفاصيل التقنية</summary>
NavPop.kt (جديد)، BottomNav.kt، JoyboyBrowserBar.kt، YtProUi.kt، Settings.kt (loaderPicker)، Spinner.kt، JoyHost.kt، MainActivity.kt (openSearch).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2285.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/NavPop.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Spinner.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
➕ أضاف:  app/src/main/res/drawable/jb_yt_home.xml
➕ أضاف:  app/src/main/res/drawable/jb_yt_me.xml
➕ أضاف:  app/src/main/res/drawable/jb_yt_subs.xml
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
➕ أضاف:  docs/refs/v2285/mock-1.jpg
➕ أضاف:  docs/refs/v2285/mock-2.jpg
➕ أضاف:  docs/refs/v2285/mock-3.jpg
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2284-run727` (للرجوع: Actions ← Rollback)
