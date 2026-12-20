# Joyboy v2116 — ترجمات المحركات الجديدة تتشاف وتتمسح وتتسترجع (فوق v2115)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- المحركات الجديدة (جي ترانس، سينس فويس، Arasr، تعرّف النظام، هاردسب، جروك) بتحفظ ترجمتها في فولدر لوحدها (`progress-<محرك>`)، وباقي التطبيق كان بيبص على `progress` بس.
- دلوقتي: الزرار الأحمر بيمسح ترجماتها، واسترجاع الجلسة بيرجّعها، ومكتبة الترجمات بتقرا/تعدّل/تمسح منها.
- المتخفي وتغيير اسم الفيديو وحذفه من المعرض كمان بقوا يغطّوها.

## ⚠️ لسه ما اتعملش
- الاستكمال/الإعادة في الخلفية للمحركات الجديدة (لسه بيشتغل على جيميناي بس).
- دمج مكتبة الترجمات مع سجل اللوجات وحذف أدوات ملفات الترجمة (الباتش الجاي).

<details><summary>التفاصيل التقنية</summary>

- `ProgressDirs.kt` جديد: `names/dirs/find/deleteAll`. مضاف في `kt_manifest.txt`.
- `PanicVault.kt`: `dirsNow(ctx)` في النشاط والنسخ والاسترجاع (والاسترجاع بيضيف `progress-*` اللي في النسخة).
- `TrLib.kt` و`MediaOps.kt` و`Player.kt` (المتخفي): استخدام `ProgressDirs`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2116.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaOps.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PanicVault.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/ProgressDirs.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLib.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2115-run557` (للرجوع: Actions ← Rollback)
