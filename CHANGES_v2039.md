# Joyboy v2039 — المتصفح بقى جزء من البرنامج: مفيش سلايد النظام (فوق v2038)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لما كنت بتدخل المتصفح أو تخرج منه كانت الصفحة كلها بتتزحلق من الشمال لليمين (حركة النظام) بدل حركتنا. دلوقتي المتصفح بيدخل ويخرج بنفس حركة باقي الصفحات.
- أول صفحة بعد المتصفح (السجل، يوتيوب...) كانت بتاخد نفس السلايد وتبوّظ حركتها لحد ما تعدّي على صفحة تانية. ده كمان اتصلح من نفس السبب.

## ⚠️ خد بالك
- المتصفح مبقاش له كارت لوحده في التطبيقات الأخيرة، بقى جوه كارت Joyboy.
- لما تروح من المتصفح للميديا أو يوتيوب، الصفحة بتتقفل وتتفتح تاني لما ترجع: تبويباتك بترجع زي ما هي، بس الصفحة نفسها ممكن تتحمّل من جديد.
- جرّب: فتح المتصفح من الشريط · الرجوع منه بزرار الرجوع · الانتقال منه للسجل ويوتيوب والميديا · فتح رابط من برنامج تاني · تشغيل فيديو بعد التقاطه من المتصفح.

<details><summary>التفاصيل التقنية</summary>
السبب: clint/src/main/AndroidManifest.xml كان على browser.MainActivity فيه taskAffinity=${applicationId}.browser (تاسك منفصل) فأندرويد كان بيعمل انتقال تاسكات بيتجاهل overridePendingTransition. اتشال الـtaskAffinity (launchMode فضل singleTask).
المتصفح.MainActivity.finish() بينده JoyHost.pageExit (جديد) وJoyApp بيربطه بـ overridePendingTransition(page_in_left, page_out). WebAppActivity (اختصارات الويب) مش متأثرة.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2039.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   clint/src/main/AndroidManifest.xml
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2038-run481` (للرجوع: Actions ← Rollback)
