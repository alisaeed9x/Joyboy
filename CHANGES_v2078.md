# Joyboy v2078 — إصلاح تفريغ اليوتيوب + شريط المتصفح أصغر وأيقونات بس (فوق v2077)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- محرك اليوتيوب (تفريغ وترجمة من رابط اليوتيوب) كان بيقف بخطأ 404 لأن اسم الموديل «gemini-3-flash» مش موجود عند جوجل. الاسم الصح «gemini-3-flash-preview». الافتراضي بقى «gemini-flash-latest» (اسم ثابت بيشتغل دايمًا)، وفي القايمة «gemini-3-flash-preview» وغيره.

## ✨ جديد
- شريط أدوات المتصفح: أيقونات بس من غير كتابة، وأقل ارتفاع بكتير، ومعتم (مش شفاف ومايغطيش الصفحة).
- «المزيد/أقل» اتشالت: الأزرار صف واحد بتسحبه يمين وشمال زي زمان، والطوارئ ثابتة في أوله.
- شريط العنوان (اللينك) بقى تحت، فوق شريطي الأدوات (مرة واحدة بس؛ ولو غيّرته من إعدادات المتصفح بيفضل على اختيارك).
- مقبض صغير (⌄) فوق شريط أدوات المتصفح: بيخفي/يظهر شريط الأدوات وشريط العنوان مع بعض.

## ⚠️ خد بالك
- لو عايز شريط العنوان فوق تاني: إعدادات المتصفح ← موضع شريط العنوان.

<details><summary>التفاصيل التقنية</summary>
EngYt.models / EngGtransApi.TR_MODELS / EngGemModels.quota. JoyboyBrowserBar.buildBrowser: صف واحد + HorizontalScrollView، capsule(fill=0xFF). JoyHost.wrap(setAddrHidden) + المقبض في barsBox، MainScrollDelegate.setBarsHidden (animateBars للتوب والبوتوم). JoyApp: ترحيل address_bar_position=bottom مرة واحدة (joy_addr_bottom_2078).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2078.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGemModels.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngGtransApi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngYt.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/delegates/MainScrollDelegate.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2077-run518` (للرجوع: Actions ← Rollback)
