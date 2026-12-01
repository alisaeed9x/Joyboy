# v1511

1. [إصلاح] بيلد v1510 وقع على أخطاء compile: ما كانش صح إن Engine ينفّذ العقد مباشرة (التنفيذ في LocalEngine)، وTrVersion مش متغيّر داخل Engine، وLegacyMigrations محتاجة Context. الإصلاح: headless/onFinished/fatal رجعوا أعضاء عاديين في Engine، وVersion بقى TrVersion، وLegacyMigrations.run(ctx).

> **ما اتجرّبش على جهاز.**


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1511.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemEngine.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LegacyMigrations.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1510-run320` (للرجوع: Actions ← Rollback)
