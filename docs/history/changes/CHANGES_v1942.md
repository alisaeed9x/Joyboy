# Joyboy v1942 — إصلاح بيلد v1941 (فوق v1941)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- البيلد كان بيقع في كود Clint: منتقي الألوان الخارجي مش متوافق مع نسخة كوتلن، وسطرين كودهم محتاجين صيغة أبسط، وتعارض في تصريح التخزين مع التطبيق.
- منتقي الألوان بقى مدمج (3 سلايدرات + كود HEX) بدل المكتبة الخارجية.

<details><summary>التفاصيل التقنية</summary>

- `ClintColorPicker.kt`: شيل skydoves واستبداله بـSlider (hue/sat/value)؛ شيل التبعية من `clint/build.gradle.kts`.
- `DownloadLog.kt:330` `message!!` في when؛ `ParallelDownloader.kt:55` بقت block body.
- `clint/src/main/AndroidManifest.xml`: `WRITE_EXTERNAL_STORAGE maxSdkVersion` 29 ← 28 زي التطبيق.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1942.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/build.gradle.kts
✏️ عدّل:   clint/src/main/AndroidManifest.xml
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadLog.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/ParallelDownloader.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/ui/ClintColorPicker.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1941-run452` (للرجوع: Actions ← Rollback)
