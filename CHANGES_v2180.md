# Joyboy v2180 — جودة يوتيوب، الأغنية اللي بعدها، وشريط الميديا (فوق v2179)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- يوتيوب كان ممكن يتحبس على 144 ومفيش جودات تانية → قايمة الجودات بقت كاملة دايمًا، والجودة الافتراضية بتحدد البداية بس. ولو كانت متسجلة 144 بترجع «أعلى جودة» مرة واحدة.
- الأغنية لما تخلص ما كانتش بتنقل للي بعدها (خصوصًا صوت يوتيوب) → بقت بتنقل.
- شريط «فيديوهات / موسيقى» كان بيختفي بعد ما تخرج من أغنية شغالة وترجع → بقى بيرجع، والأغنية مكمّلة في الشريط الصغير.

## ⚠️ خد بالك
- جرّب: جودة فيديو يوتيوب، أغنية لآخرها والشاشة مقفولة، والرجوع للميديا من يوتيوب ومن المتصفح.

<details><summary>التفاصيل التقنية</summary>
MtYt.build/video، Sniffer.fetchPick، JoyApp (ytq_fix2180)، MusicEngine (stallTick/onEnded)، MusicUi.collapseFull، Main.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2180.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtYt.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Sniffer.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2179-run622` (للرجوع: Actions ← Rollback)
