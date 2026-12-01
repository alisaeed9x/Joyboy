# v1500

> **ما اتجرّبش على جهاز.** S9 من خطة فصل المحرك: المحرك التجريبي «إيكو» (مخفي) + اختبار عزل.

1. [ميزة] `EngEcho.kt`: `EchoPlug` (معرّف `echo`) بمفاتيحه في `e.echo.keys` وإعداداته في `e.echo.*`، وجلسة فاضية بلا نت ولا مفاتيح ولا ملفات.
2. [تحسين] `EngineRegistry.ALL` بقت ديناميكية: إيكو مخفي وبيظهر في قايمة المحركات الموجودة بس لما الإعداد المخفي `dev_engines` = 1. من غير الإعداد ده اختيار إيكو مابيغيّرش المحرك.
3. [ميزة] `app/src/test/.../EngineIsolationTest.kt` (devtest بره الـAPK): بيجرّب الهجرة وعزل الإعدادات والمفاتيح والكوتة بين جيميناي وإيكو. ما اتشغّلش لسه.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1500.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngEcho.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineRegistry.kt
➕ أضاف:  app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1499-run309` (للرجوع: Actions ← Rollback)
