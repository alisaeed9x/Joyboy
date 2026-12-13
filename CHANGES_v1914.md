# Joyboy v1914 — إصلاح بيلد v1913

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- بيلد v1913 كان بيفشل بسبب سطر واحد في المشغّل (فحص اتجاه الشاشة جوه جزء داخلي). اتصلح، وباقي تعديلات v1913 زي ما هي.

<details><summary>التفاصيل التقنية</summary>

- Player.kt: `DeviceUi.forcesLandscape(this)` → `this@PlayerActivity` في الثلاث أماكن (السطر 8437 كان جوه كائن مجهول: Argument type mismatch).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1914.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1913-run425` (للرجوع: Actions ← Rollback)
