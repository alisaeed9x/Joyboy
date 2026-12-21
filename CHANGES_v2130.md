# Joyboy v2130 — أزرار الترجمة جوه مشغّل Lite (فوق v2129)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- في مشغّل Lite بقى فيه شريط أزرار الترجمة (بيظهر مع الكنترولز): **▶ ترجم** · **⏸ مؤقت / ▶ كمّل** · **⏹ وقف** · **⚙ إعداد الترجمة** · **💬 عدّاد الجمل (المترجم/الكل)** بيفتح قايمة الجمل (ضغطة على جملة تنقلك لمكانها) · **📶 استهلاك النت** · **📜 اللوج**.
- الجملة المترجمة بتظهر على الفيديو في وقتها، وبتكمّل تتحدّث لوحدها كل ما الترجمة تتقدّم.
- زرار «ترجم» لو الترجمة لسه ما اتظبطتش بيفتح معالج الإعداد الأول.

## ⚠️ خد بالك
- الترجمة هنا بتشتغل زي «الترجمة في الخلفية»: بتكمّل من آخر مكان ترجمته للفيديو ده، مش من مكان التشغيل الحالي.
- اللي لسه بيرجع للمشغّل الأساسي: الفتح بطلب ترجمة تلقائية، ويوتيوب بصوت منفصل.
- جرّب: ابدأ ترجمة، وقّفها، كمّلها، افتح الجمل واللوج، وغيّر الإعداد.

<details><summary>التفاصيل التقنية</summary>

- `:nvplayer`: ملف جديد `NvTr.kt` فيه `NvTrApi` و`NvTr.api` و`NvTrLayer` (Compose)، وبيتركّب في `VideoScreen.kt` آخر الـBox. `NvLiteActivity.seekNow()`.
- التطبيق: `PlyNvTr.kt` (`NvTrImpl`) بينفّذ الواجهة فوق `BgJobs`/`BgService` (نفس محرك الترجمة الخلفي، ونفس ملف التقدّم)، والإعدادات من `TrWizard.show`. التسجيل في `NvLiteBridge.install()`.
- ما اتغيّرش أي مالك قرار: البدء بيعدّي على `BgJobs.enqueue` زي باقي الخلفية. `PlyNvPlug.slots` بقت TOP + OVERLAY.
- ملف `.kt` جديد اتضاف في `kt_manifest.txt`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2130.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvPlug.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/NvLiteActivity.kt
➕ أضاف:  nvplayer/src/main/java/com/devson/nvplayerlite/NvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/ui/screens/VideoScreen.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2129-run572` (للرجوع: Actions ← Rollback)
