# Joyboy v2117 — دمج مكتبة الترجمات مع سجل اللوجات + سجل الخلفية (فوق v2116)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ اتغيّر
- «📚 مكتبة الترجمات» و«🗂 سجل اللوجات» بقوا شاشة واحدة بتبويبين (الترجمات · الجلسات). الجلسات فيها ▶ شغّل بالترجمة دي زي ما كان.
- «أدوات ملفات الترجمة» اتشالت.
- «المزيد»: البلاطة الواحدة اتحطت في مجموعة «الأقسام» (6 بلاطات: 3+3)، ومجموعة «الترجمة» الفاضية اختفت — من غير أماكن فاضية.
- الترجمة في الخلفية (أي محرك، الجديد زي جيميناي) بقت بتتسجّل في سجل اللوجات لما تخلص أو توقف.
- زرار «افتح سجل اللوجات» في الإعدادات بيفتح تبويب الجلسات.
- `AI_GUIDE.md`: قسم جديد بقاعدة أي محرك جديد (الفولدرات، `ProgressDirs`، التسجيل).

## ⚠️ لسه
- الاستكمال في الخلفية بيشتغل بالمحرك المختار وقت التشغيل (مش المحرك اللي ترجم الفيديو أول مرة).

<details><summary>التفاصيل التقنية</summary>

- `TrHubUi.kt` جديد (في `kt_manifest.txt`). `TrLibUi` و`LogArchiveUi`: `content()/attach(d)/show()`، و`TrLibUi.stop()` بقت عامة.
- `SubTools.kt`: اتشالت `SubToolsUi` وفضل `SubTools` (محتاجه «نسخ نص الفيديو»). `Main.kt`: اتشال معالج REQ_MAIN/REQ_MERGE.
- `BgTranslate.kt`: `LogArchive.start/append/save` بعد `engine.saveNow()`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   AI_GUIDE.md
➕ أضاف:  CHANGES_v2117.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BgTranslate.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchiveUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubTools.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TrHubUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLibUi.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2116-run558` (للرجوع: Actions ← Rollback)
