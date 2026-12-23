# Joyboy v2211 — التنقل بين الفيديوهات والأغاني، والتحديد المتعدد (فوق v2210)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- «التالي تلقائي: مقفول» كان بيشغّل اللي بعده فورًا → بقى مابيشغّلش حاجة من نفسه.
- زرار ⏭ وانت مشغّل «المحدد» أو العشوائي كان بيروح للي بعده في الفولدر → بقى يمشي على القايمة اللي اخترتها.
- وقت التحديد، ⋮ اللي جنب ملف كانت بتشارك واحد بس → بقت على كل المحدد.
- فولدرات وملفات محددين مع بعض: الملفات كانت بتتجاهل → بقت محسوبة.
- الأغاني كانت بتتشارك على إنها فيديو → بقت صوت.
- أغنية وقّفتها بإيدك أثناء مكالمة ماترجعش تشتغل لوحدها.
- المتصفح: صفحة تقيلة توقّع العرض ماتقفلش التطبيق.

## ✨ جديد
- شريط التحديد فيه «📤 مشاركة» و«📋 نسخ» (بينسخ الأسماء).
- في قايمة الأغنية: «⏭ شغّلها بعد الحالية» و«➕ آخر قايمة التشغيل».

<details><summary>التفاصيل التقنية</summary>
Player: v469AutoNext, endButtons, stepOrSeek. MusicEngine.enqueue وresumeOnFocus. LibraryUi: selMenu/applySelBar. MediaOps.shareType. ClintWebViewClient.onRenderProcessGone.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2211.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LibraryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaOps.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/webview/ClintWebViewClient.kt
➕ أضاف:  docs/AUDIT_logic.md
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2210-run654` (للرجوع: Actions ← Rollback)
