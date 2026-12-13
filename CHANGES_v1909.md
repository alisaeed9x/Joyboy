# Joyboy v1909 — «جي ترانس» بقى بيظهر في شيت الصوت (فوق v1908)

> **اتعمل compile على CI للنسخة السابقة. ماتجرّبتش على جهاز.**

## 🐞 اتصلح
- محرك «جي ترانس» كان مسجّل لكن مش ظاهر في شيت «🎧 الصوت» جنب جيميناي وجروك وسينس فويس. دلوقتي بيظهر، ومعاه اختياراته (طول المقطع، المتكلمين، سياق الترجمة) تحت.

<details><summary>التفاصيل التقنية</summary>

- شيت الصوت بيفلتر المحركات بـ`TrState.isAudioEngine` (= `audioIn` أو `onDevice` أو `cloudAsr`). `GtransPlug.caps` ماكانش فيه أي واحد منهم. أضفنا `audioIn = true` (مستخدمة للفلتر ده بس + جيميناي). `cloudAsr` فضلت false لأن الموديل بيرقّم بنفسه.
- الملف: `EngGtransPlug.kt` سطر الـcaps بس.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1909.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGtransPlug.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1908-run423` (للرجوع: Actions ← Rollback)
