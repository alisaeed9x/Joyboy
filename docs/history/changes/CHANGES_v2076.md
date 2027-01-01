# Joyboy v2076 — تحميل يوتيوب: لما يجي 403 يجرّب مصدر رابط تاني لوحده (فوق v2075)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- على الموبايل اللي بتفتح عليه البرنامج لأول مرة وحسابك مسجّل، دوسة ⬇ تحميل (فيديو أو صوت) كانت بتفشل بـ«Server error 403». الفيديو بيتشغّل عادي لكن الرابط اللي بيتجاب للتحميل بيتقفل من يوتيوب. دلوقتي لما التحميل ياخد 403: البرنامج بيعرّف المحرك إن الطريق ده اتحرق، بيجيب رابط جديد من مصدر تاني، ويحمّل بيه (لحد 3 محاولات)، وفي «المهام» هتشوف «الرابط اتقفل (403) — بجرّب مصدر تاني…».
- التحميلة الفاشلة بـ403 مبقتش بتفضل في مركز التحميل بزرار 🔁 على نفس الرابط الميت (كانت بتفشل تاني)؛ 🔁 في صفحة «المهام» بتجيب رابط جديد.

## ⚠️ خد بالك
- لو لسه 403 بعد 3 محاولات، افتح 📜 اللوج وابعتلي سطور «Tasks:download» وأي سطر فيه NetPath/player-ring.
- اتغطّى زرار التحميل من كروت يوتيوب وقايمة الجودات؛ تحميلات المشغّل والتلفزيون لسه على المسار القديم.

<details><summary>التفاصيل التقنية</summary>
المالك: MtYt (جلب روابط يوتيوب). جديد MtYt.mediaForbidden(id) = VideoInfoService.markCurrentPlaybackRouteForbidden + YouTubeServiceManager.applyNoPlaybackFix + مسح كاش الفيديو. لفة إعادة محاولة (3) عند «403» في Main.ytDownload و YtDlTask.start. JoyDl.run بيشيل عنصر Clint الفاشل بـ403.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2076.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyDl.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtYt.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtThumbBtns.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2075-run516` (للرجوع: Actions ← Rollback)
