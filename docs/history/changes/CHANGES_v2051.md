# Joyboy v2051 — حجم أصغر + يوتيوب على الرئيسية (فوق v2050)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- يوتيوب بيفتح على الصفحة الرئيسية بدل الاشتراكات.
- البرنامج أصغر: مكتبة الهارد سب بتتنزّل لوحدها على الواي فاي، وعلى الداتا بيسألك لما تحتاجها.

## ⚠️ خد بالك
- لحد ما المكتبة تنزل، الهارد سب بيترسم بالشكل القديم.
- جرّب الهارد سب بعد التنزيل.

<details><summary>التفاصيل التقنية</summary>

- `libass.so` اتشالت من الـAPK (`jniLibs.excludes`) واتضافت في `native-libs/` و`NativeLibs.ALL` (`ass`)؛ `AssSub.ensureLib` بيحمّلها قبل إنشاء `Ass`.
- `YtProUi.landTab()` بقى 0.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2051.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AssSub.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NativeLibs.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
➕ أضاف:  native-libs/ass-0.5.1-arm64-v8a.so.gz
➕ أضاف:  native-libs/ass-0.5.1-armeabi-v7a.so.gz
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2050-run491` (للرجوع: Actions ← Rollback)
