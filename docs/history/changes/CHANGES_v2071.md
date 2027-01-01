# Joyboy v2071 — إصلاح البيلد (فوق v2070)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- البيلد كان بيفشل في اختبار عزل المحركات لأنه كان مستني قايمة المحركات من غير «محرك اليوتيوب». اتحدّث الاختبار بس، ومفيش تغيير في سلوك التطبيق.

<details><summary>التفاصيل التقنية</summary>
EngineIsolationTest.kt: قايمة EngineRegistry.ALL المتوقعة بقت gemini · groq · frametext · gtrans · ytgem (وecho مع dev_engines).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2071.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/test/java/devtests/engineisolationtest/EngineIsolationTest.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2070-run511` (للرجوع: Actions ← Rollback)
