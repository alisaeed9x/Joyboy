# Joyboy v2005 — نسخة واحدة بس في كل ريليز (فوق v2004)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🗑️ اتشال
- نسخة «الموبايل الأصغر» (arm64) اتشالت: كل ريليز دلوقتي فيه نسخة **universal** واحدة بس تشتغل على كل الأجهزة (موبايل وتلفزيون 32-bit).
- شاشة التحديث ماعادش فيها سؤال «اختار النسخة» — زرار «تحديث» بينزّل النسخة الوحيدة على طول.

## ⚠️ خد بالك
- حجم التحميل ثابت (النسخة الكبيرة) لحد ما المكتبات الكبيرة تتفصل وتتنزّل بعد التثبيت (الخطوات الجاية).
- لو لقيت تحديث قديم نازل بنسخة «صغيرة» من قبل، الشاشة هتتجاهله وتنزّل الجديد.

<details><summary>التفاصيل التقنية</summary>

- `app/build.gradle.kts`: `splits.abi` فضل مفعّل بس من غير `include("arm64-v8a")` + `isUniversalApk = true` ← AGP بيطلّع `app-universal-debug.apk` لوحده، فـ`build.yml` بيسمّيه `-universal` زي ما هو (من غير لمس `.github`).
- `Upd.kt`: شيل ربط `altUrl/altSize` في `fetchAll` وشيل نافذة «اختار نسخة التحديث» من `startApp` (الحقول فاضلة في `AppInfo` عشان كاش الحالة القديم).
- `UpdateSheet.kt`: شيل `pickSmallAsset`. `pickApkAsset` فاضل (بيفضّل universal وعنده fallback للمعمارية للريليزات القديمة).
- م1 من `docs/JOYBOY_LIGHT_APK_PLAN.md`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2005.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Upd.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/UpdateSheet.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2004-run474` (للرجوع: Actions ← Rollback)
