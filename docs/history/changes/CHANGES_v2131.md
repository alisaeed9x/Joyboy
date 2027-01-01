# Joyboy v2131 — Lite بيبدأ الترجمة التلقائية ويشغّل الصوت المنفصل (فوق v2130)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- أي فتح طالب ترجمة تلقائية بقى بيفتح في Lite وبيبدأ الترجمة لوحده (لو الترجمة لسه ما اتظبطتش بيفتح معالج الإعداد الأول).
- فيديوهات يوتيوب (والروابط اللي صورتها وصوتها لينكين منفصلين) بتتشغّل في Lite بالصوت، من غير ما ترجع للمشغّل الأساسي.
- ترجمة فيديو يوتيوب في Lite بتتفرّغ من لينك الصوت.

## ⚠️ خد بالك
- جرّب يوتيوب بجودة عالية (صوت منفصل): المفروض الصوت والصورة مظبوطين مع بعض والتقديم شغّال. لو في مشكلة قولي.
- لو المصدر ما اتشغّلش في Lite لأي سبب، لسه بيرجع للأساسي لوحده.

<details><summary>التفاصيل التقنية</summary>

- `Video.audioUri` جديد. `PlayerManager.playVideo`: لو `audioUri` موجود → `MergingMediaSource(Progressive(video), Progressive(audio))`.
- `NvLiteActivity.handle`: اتشال التحويل للأساسي لـ`aurl` و`autotr`؛ `play(..., audio, auto)` وبعد 700ms بينده `NvTr.api.start`. هيدرز لينك الصوت بتتسجّل في `NvHttp`.
- `NvTrImpl.go`: لو فيه `audioNow()` الـ`BgJob.url` = لينك الصوت (الـvid لسه من لينك الصورة).
- `PlyNvPlug.caps` + `TR_AUDIO`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2131.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyNvTr.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/NvLiteActivity.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/model/Video.kt
✏️ عدّل:   nvplayer/src/main/java/com/devson/nvplayerlite/player/PlayerManager.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2130-run573` (للرجوع: Actions ← Rollback)
