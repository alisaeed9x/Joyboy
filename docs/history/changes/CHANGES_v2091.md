# Joyboy v2091 — كمّل المشاهدة من النت: اصطياد تلقائي من صفحة الفيديو بنفس الحجم والطول (فوق v2090)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- فيديو النت اللي بتفتحه من السجل ولسه ماشتغلش بعد **10 ثواني**: التطبيق يفتح صفحة الفيديو لوحده في الخلفية (من غير ما تشوفه) ويدوّر على لينك جديد، **بالتوازي** مع محاولة اللينك القديم، ولو لقى لينك بنفس الحجم (MP4) أو نفس الطول (HLS) يشغّله من نفس المكان اللي وقفت عنده.
- لو اللينك القديم لسه شغّال: بيظهر إشعار «✓ اللينك القديم لسه شغّال — كمّلنا على طول».
- كل فيديو بيتحفظ معاه لينك صفحته + حجمه وطوله (بيتسجّلوا أول ما الفيديو يشتغل)، فالمطابقة تشتغل حتى لو اللينك الجديد مختلف تمامًا.
- الأجزاء اللي اتحمّلت في الكاش بتفضل شغّالة بعد تجديد اللينك (لفيديو MP4 ولينك الـHLS الرئيسي).
- في «مركز التنزيلات» زرار جديد بيوريك حجم كاش الفيديو ويمسحه.

## ⚠️ خد بالك
- الفيديوهات القديمة المحفوظة قبل النسخة دي ماعندهاش حجم/طول محفوظ لحد ما تتفتح مرة وتشتغل؛ لحد وقتها المطابقة بتستخدم الطريقة القديمة (نفس الاسم/المسار).
- مقاطع HLS اللي لينكاتها فيها توكن ممكن تتحمّل تاني بعد تجديد اللينك (الكاش بيتعرّف على الملف الرئيسي بس).
- الزرار الأحمر لسه **مابيمسحش** كاش الفيديو (net_cache) — مكتوب كملاحظة، محتاج نسخة جاية.

<details><summary>التفاصيل التقنية</summary>
ملف جديد WebResume.kt (sizeOf بـRange 0-0، hlsDurMs بمجموع EXTINF، same بالطول ±2ث/1% ثم الحجم ±0.2%) وفي kt_manifest. WebVid: حقلين size/durMs (نفس web_videos.json — WIPED). LinkRefresh.run: معاملين oldSize/oldDurMs وفحص كل لينك جديد (حد أقصى 8) في ثريد. Player: silentRecapture بعد 10ث، webReadyNote (إشعار + حفظ البصمة)، NetCache.alias في applyNewLink. NetCache: alias/sizeBytes/clear + CacheKeyFactory. NetStatsUi: زرار كاش الفيديو.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2091.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CastCache.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LinkRefresh.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetStatsUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/WebResume.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/WebVideos.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2090-run532` (للرجوع: Actions ← Rollback)
