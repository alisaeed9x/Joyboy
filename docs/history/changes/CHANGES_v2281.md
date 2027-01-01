# Joyboy v2281 — موسيقى التلفزيون، ولغات تليجرام (فوق v2280)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- «التالي» و«السابق» من الموبايل ما كانوش بينقلوا للفيديو أو الأغنية على التلفزيون → بقوا بيمشوا على القايمة اللي كنت فاتحها.
- الأغنية المبعوتة من الموبايل كانت بتتفتح على التلفزيون في مشغّل الفيديو → بقت بتتفتح في مشغّل الموسيقى.

## ✨ جديد
- دوسة على أغنية وإنت متصل بالتلفزيون بتسألك: تلفزيون ولا موبايل.
- شاشة موسيقى التلفزيون: الدواير تحت بعض في تلت الشاشة، والكلمات في الباقي وبتتحرك مع الأغنية.
- لغات تليجرام في مركز الموديلات: العربي والإنجليزي والياباني ظاهرين، والباقي جوه «لغات أخرى» ببحث.

## ⚠️ خد بالك
- جرّب «التالي» من ريموت التلفزيون والبرنامج مفتوح على الموبايل: القايمة عند الموبايل، فلو الموبايل مقفول ممكن النقلة تتأخر أو ما تحصلش.
- لازم التحديث يتسطّب على الموبايل والتلفزيون الاتنين.

<details><summary>التفاصيل التقنية</summary>
TvQueue (MediaOps.kt)، TvAudio (MusicService.kt)، MusicUi tvMode/tvLyrics/tvqArt، OrbView.vertical، TvDirect/Main: how=audio مايروحش لمشغّل الفيديو، CastServer: mime للصوت، ModelCenterUi.tgPacksCard.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2281.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CastServer.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngTelegram.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaOps.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/ModelCenterUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/OrbPlayer.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayTarget.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvDirect.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2280-run723` (للرجوع: Actions ← Rollback)
