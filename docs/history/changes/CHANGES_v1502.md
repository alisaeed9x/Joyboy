# v1502

> **اختبار CI فعلي.** أول تشغيل لاختبار العزل في GitHub (خطوة جديدة في build.yml بموافقة علي): 19 من 20 نجحوا.

1. [إصلاح] `EngineIsolationTest.kt`: فحص «رجوع لجيميناي» فشل بسبب الاختبار نفسه مش الكود: Cfg.snap مابتتحدّثش مع FakePrefs بعد الهجرة (في التطبيق Cfg.init بيأخدها بعد الهجرة). الاختبار بيحدّثها بإيده زي Cfg.init.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1502.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1501-run311` (للرجوع: Actions ← Rollback)
