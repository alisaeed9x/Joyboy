# Joyboy v1940 — إصلاح اختبار عزل المحركات (فوق v1939)

> **ما اتجرّبش على جهاز.** التطبيق نفسه اتبنى سليم في البيلد اللي قبله.

## 🐞 اتصلح
- البيلد كان بيقع في اختبار فحص المحركات لأنه لسه فاكر إن PP-OCR موجود في قايمة المحركات، وإنت شلته في v1937. الاختبار اتظبط على القايمة الجديدة، ومفيش أي تغيير في التطبيق نفسه.

<details><summary>التفاصيل التقنية</summary>

- `EngineIsolationTest.kt` سطر «إيكو مخفي افتراضيًا» و«إيكو ظاهر مع dev_engines»: شيلت `"paddle"` من القوايم المتوقعة (`gemini, groq, frametext, gtrans` + `echo` مع dev_engines).
- كومبايل الـAPK في v1939 نجح (`BUILD SUCCESSFUL`)، والفشل كان في خطوة Engine isolation tests بس.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1940.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1939-run450` (للرجوع: Actions ← Rollback)
