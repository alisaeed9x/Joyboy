# Joyboy v2072 — شريط المتصفح الجديد + طوارئ للجلسة بس + حفظ أكتر بعد التحديث (فوق v2071)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **زرار 🚨 الطوارئ كان بيمسح كل حاجة** (كل السجل وكل اللوجات وكل الفيديوهات). دلوقتي بيمسح اللي حصل من ساعة ما دخلت البرنامج بس: الصفحات والبحث اللي فتحتها، الفيديوهات اللي اتصطادت أو اتشغّلت، تشغيلات اللوجات، والتبويبات اللي قفلتها. القديم بيفضل زي ما هو.
- **زرار «امسح الكوكيز» في الإعدادات كان بيقول اتمسحت من غير ما يمسح فعلًا.** بقى بيمسح فعلًا.
- **«الإعدادات» جوه المتصفح مابتفتحش:** بقت بتفتح إعدادات المتصفح الجديدة جوه Joyboy.

## ✨ جديد
- **زرار الطوارئ 🚨 بقى لوحده ثابت** في أول الشريط (مش بيتحرك مع باقي الأزرار) عشان تدوس عليه بسرعة.
- **🛡 مانع الإعلانات و 🚫 مانع النوافذ المنبثقة:** لو شغّالين بيبانوا منوّرين (خلفية ولون)، ولو مقفولين بيبانوا باهتين. نفس الكلام على 🕶 الخفي و 🖥 الديسكتوب و 📺 التلفزيون.
- **➕ تبويب جديد** جنب زرار الخفي، و **🔍 بحث في الصفحة** ظاهر في الشريط، و **⚙ إعدادات**.
- **زرار «المزيد»:** بدل ما تسكرول يمين وشمال، بتدوس عليه فالأزرار بتتفرد في صفين أو تلاتة تحت بعض، وتدوس تاني (أقل) فترجع.
- **زرار «ترتيب»** (جوه المزيد): بتحرّك كل زرار فوق أو تحت بالسهم وتحفظ، والترتيب بيفضل بعد تحديث البرنامج، وفيه زرار «الترتيب الأصلي».
- **إعدادات المتصفح الجديدة** في إعدادات Joyboy: أزرار لكل قسم (كل الإعدادات · الخصوصية والمواقع · التنزيل).

## 💾 اتحفظ بعد التحديث (كان بيضيع)
- مفضلة المتصفح، وإعدادات المتصفح (الصفحة الرئيسية، محرك البحث، الحماية…).
- قوائم المشاهدة وإحصائيات المشاهدة وعلامات وتكرارات الفيديو، والجمل المحفوظة، وقاموس الكلمات والبطاقات، ومكتبة الترجمة، وسجل الفتوى.
- (اللي كان محفوظ قبل كده زي المفاتيح وسجل المشاهدة واللوجات وسجل التحميل وسجل المتصفح فضل زي ما هو.)

## ⚠️ خد بالك
- الطوارئ مابقتش بتمسح بيانات المواقع المخزّنة (WebStorage) ولا سجل التلفزيون، لأن دول مالهمش وقت نقدر نحدد بيه الجلسة. التبويبات المفتوحة كلها لسه بتتقفل.
- «بداية الجلسة» = من لحظة ما البرنامج اشتغل. لو سيبته شغّال في الخلفية أيام، الجلسة بتفضل من أول ما اشتغل.
- جرّب على الجهاز: فتح «⚙» من المتصفح، والمزيد والترتيب.

<details><summary>التفاصيل التقنية</summary>
JoyHost: sessionStartMs · openAppSettings · BrowserOps.newTab/openSettings · wrap بارتفاع WRAP للشريط. MainActivity.panicSession: SearchHistoryManager.deleteSince + TabSessionManager.deleteClosedSinceAsync (من غير clearAll ولا WebStorage). onPanic (JoyApp): PlayTarget.wipeWatchHistorySince + BrowserStore.clearHistorySince + LogArchive.deleteSince (Recents/PubHistory/YtHistory/WebVideos.clearSince). JoyboyBrowserBar.buildBrowser أُعيد بناؤه (مفتاح الترتيب br_bar_order). BrSet: مسح الكوكيز بـCookieManager + أزرار SettingsActivity. HistBackup: FILES أطول + bm (HTML مفضلة) + cp (إعدادات كلينت بدون مفاتيح فيها pass/token/secret).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2072.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Backup.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BrSet.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BrowserStore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LogArchive.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayTarget.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PubHistory.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Recents.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/WebVideos.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YoutubeUi.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/menu/MainMenuDelegate.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/tabs/TabSessionManager.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2071-run512` (للرجوع: Actions ← Rollback)
