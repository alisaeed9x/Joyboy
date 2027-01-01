# Joyboy v2099 — كاش يوتيوب بيفضل بعد قفل البرنامج ويشتغل أوفلاين (فوق v2098)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **الفيديو اللي اتحمّل جزء كبير منه ماكانش بيتفتح من الكاش بعد ما تقفل وتفصل النت:** الكاش كان مربوط بلينك الفيديو، ولينك يوتيوب بيتغيّر كل مرة (توكن/انتهاء)، فبعد القفل الكاش كان بيضيع. دلوقتي الكاش مربوط بالفيديو والجودة نفسهم، فبيفضل شغّال حتى بعد قفل البرنامج.
- **«ما قدرتش أجيب الفيديو» لما النت مقطوع:** لو مفيش لينك جديد والفيديو ليه جزء في الكاش، بيتشغّل من القرص بدل رسالة الخطأ. الجزء اللي ماتحمّلش مش هيتشغّل غير بالنت.

## ⚠️ خد بالك
- الكاش القديم (قبل التحديث) مربوط بلينكات قديمة، فمش هيتعرّف عليه. شغّل الفيديو مرة تحمّل منه، وبعدها هيشتغل أوفلاين.
- يتحفظ آخر 30 فيديو بس للتشغيل أوفلاين.
- الزرار الأحمر 🚨 دلوقتي بيمسح كاش الفيديو وقايمة الأوفلاين كمان.
- جرّب: شغّل فيديو لحد ما يحمّل جزء، اخرج واقفل البرنامج، افصل النت، افتحه من السجل.

<details><summary>التفاصيل التقنية</summary>
NetCache.bindStable/cachedStable + stableMap في مفتاح الكاش (alias الأول). MtYt.video: bindKeys (yt:id:itag:xtags) + saveOffline (SharedPreferences yt_off_v1، آخر 30)، MtYt.offline(id) بيرجّع Got من النسخة المحفوظة لو الكاش >= 256KB، MtYt.wipeOffline. Player.startYtPend: لو فشل الجلب في المحاولة fresh ← MtYt.offline. JoyApp.onPanic: MtYt.wipeOffline + NetCache.clear. panic_registry: yt_off_v1 وnet_cache = WIPED.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2099.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CastCache.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtYt.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   dev-tests/panic_registry.txt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2098-run540` (للرجوع: Actions ← Rollback)
