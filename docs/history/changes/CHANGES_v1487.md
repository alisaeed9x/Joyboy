# v1487

> **ما اتجرّبش على جهاز.**

1. [حذف] صفحة «أنا» في يوتيوب: اتمسح صف «قنواتي» وصف «سجل مشاهدتي في يوتيوب» وصف «السجل العام» (والمسارات بتاعتهم FEchannels/FEhistory/!pub في YtAccount وYtProUi، وعدّاد القنوات الخاص بالصف). مزامنة الاشتراكات وتخزينها (getSubscribedChannels/feedChannels، YtStore.SUBS) ما اتلمسوش، وفلاتر الاشتراكات مش معتمدة على الصف.
2. [حذف] PubHistoryUi.kt (واجهة السجل العام القديمة) اتمسحت بالكامل مع تسجيلها في Main (onPubHistory) وكل ذكر ليها؛ PubHistory.kt (التخزين) والسجل بالرفوف (🕘 في شريط يوتيوب) فاضلين زي ما هم.


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1487.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HistRails.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/PubHistoryUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtAccount.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1486-run296` (للرجوع: Actions ← Rollback)
