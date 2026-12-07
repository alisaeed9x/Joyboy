# Joyboy v1769 — 🔧 إصلاح بيلد v1768 (اختبار عزل المحركات)

> **ما اتجرّبش على جهاز.**

## 🐞 اتصلح
- بيلد v1768 الـAPK نفسه اتبنى تمام، واللي فشل اختبار الوحدة «عزل المحركات»: سطر بيعدّ مساحات مفاتيح المحركات كان متوقع 3 محركات، وبعد إضافة قراءة PP-OCR بقوا 4. حدّثت العدد.

<details><summary>التفاصيل التقنية</summary>

`EngineIsolationTest.kt`: `...toSet().size == 3` ← `== 4` (جيميناي/جروق/قراءة الهاردسب/قراءة PP-OCR).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1769.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1768-run412` (للرجوع: Actions ← Rollback)
