# Joyboy v2087 — 🚨 الطوارئ يمسح كمان: التحميلات + إحصائيات المشاهدة + مكتبة الترجمة + لوج النت (فوق v2086)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
بعد ما تدوس 🚨 (لحاجات الجلسة دي بس، من ساعة ما فتحت البرنامج):
- **التحميلات:** بتتمسح من سجل التحميلات ومن مدير تحميلات المتصفح، **والملف نفسه بيتمسح** لو كان اتحمّل.
- **إحصائيات المشاهدة:** فيديوهات الجلسة (العنوان والمفتاح) بتتشال من قايمة «الأكتر مشاهدة». مجاميع الأيام بتفضل أرقام بس.
- **مكتبة الترجمة:** اسم الفيديو ورابطه وتقدّم الأسطر بتاعت فيديوهات الجلسة بتتمسح.
- **لوج النت:** أسماء المواقع اللي اتفتحت في الجلسة بتتكتب «فيديو مخفي»، والأعداد زي ما هي.
- (من v2086) سجل الاستهلاك: الأسماء بتتبدّل باسم عام ومابتتفتحش.

## ⚠️ خد بالك
- ده بيمسح **أي** تحميل اتعمل في الجلسة دي (حتى لو مش من المتصفح) وملفه.
- ملفات اللوج النصية ما اتلمستش (زي ما اتفقنا).
- ترجمة شغّالة في الخلفية دلوقتي ممكن لسه يبان اسمها لحد ما تخلص.
- مفيش بصمة عند الضغط؛ الحاجات بتتمسح مش بتتخبّى.

<details><summary>التفاصيل التقنية</summary>
JoyApp.onPanic (مرتين): TrLib.wipeSince (قبل Recents) · VidStats.wipeSince (حقل seen جديد اختياري في JSON) · DlHistory.wipeSince (+deleteFile) · NetLog.redactSince · NetLedger.redactSince. JoyHost.panicWipe: ClintDownloadManager.wipeSince (remove(deleteFile=true)) للتحميلات اللي startedAt/queueOrder >= بداية الجلسة.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2087.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/DlHistory.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetLog.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TrLib.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VidStats.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/ClintDownloadManager.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2086-run528` (للرجوع: Actions ← Rollback)
