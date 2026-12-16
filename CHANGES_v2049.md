# Joyboy v2049 — حجم أصغر من غير Flutter (فوق v2048)

> **ما اتعملش compile محلي ولا اتجرّب على جهاز.**

## ✨ جديد
- البرنامج حجمه أصغر (المتوقع حوالي ١٣ ميجا أقل).
- صفحة «السجل» رجعت بالشكل الأصلي للبرنامج.

## ⚠️ خد بالك
- جرّب صفحة السجل: التشغيل، والمسح، وسجل التنزيلات.

<details><summary>التفاصيل التقنية</summary>

- اتمسح `JoyFlutterHistory.kt` وفولدر `joy_flutter/`؛ `openHistRails` بينادي `HistRails.show` على طول.
- اتشالت dependency `flutter_release` ومستودعاتها من `build.gradle` وقواعد proguard والـActivity من المانيفست. خطوات Flutter في `build.yml` بتتخطّى لوحدها (`hashFiles`).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2049.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/proguard-rules.pro
✏️ عدّل:   app/src/main/AndroidManifest.xml
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/JoyFlutterHistory.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   build.gradle
🗑️ حذف:   joy_flutter/.gitignore
🗑️ حذف:   joy_flutter/lib/main.dart
🗑️ حذف:   joy_flutter/lib/motion.dart
🗑️ حذف:   joy_flutter/pubspec.yaml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2048-run489` (للرجوع: Actions ← Rollback)
