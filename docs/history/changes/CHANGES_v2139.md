# Joyboy v2139 — إصلاح البيلد وزرار فك القفل وكبسولة الترجمة الموحّدة (فوق v2138)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- نسختين v2137 و v2138 ما طلعوش بسبب خطأ في كود مشغّل Lite.
- **قفل الشاشة في Lite:** ما كانش بيظهر زرار يفك القفل، دلوقتي فيه 🔒 فوق دوس عليه.

## ✨ جديد
- **Lite:** نفس كبسولة الترجمة (النسبة وعدد الجمل) وكبسولة النت بتوع الأساسي. دوسة على الكبسولة بتفتح نفس شيت الترجمة.
- **اللوج في Lite** بيفتح نفس شاشة اللوج العام.

## ⚠️ خد بالك
- قايمة الجمل في Lite لسه مختلفة عن الأساسي.

<details><summary>التفاصيل التقنية</summary>

`NvTrApi.start/badgeView/badgeShow` (واتشال `netInfo`) · `LogArchiveUi.showGeneral` بقت عامة · زرار القفل في `VideoScreen` · قاعدة المشترك في `AI_GUIDE`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   AI_GUIDE.md
➕ أضاف:  CHANGES_v2139.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchiveUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/NvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/VideoScreen.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2138-run581` (للرجوع: Actions ← Rollback)
