# Joyboy v1713 — إصلاح كسر البيلد (engSync) — فوق v1712

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- البيلد كان بيفشل من v1711 بسبب `engSync` مش معرّفة في صف «المحرك الافتراضي» (دالة محلية في شاشة تانية). بقى بيعمل نفس الشغل مباشرة من غير الاعتماد عليها.

<details><summary>التفاصيل التقنية</summary>

`Player.kt` سطر ~4154: `engSync()` ← `engine.convDialect = Cfg.str("conv_dialect", "")` inline. الخطأ: `Unresolved reference 'engSync'` (4154:842).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1713.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1712-run392` (للرجوع: Actions ← Rollback)
