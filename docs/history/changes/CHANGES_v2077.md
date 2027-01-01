# Joyboy v2077 — تحميل المكتبات بالتتابع وشريط تقدّم + يوتيوب من غير تسجيل دخول (فوق v2076)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- **تحميل المكتبات والملفات بقى واحد ورا واحد** (مش كله مع بعض). مكتبة يوتيوب بتتنزّل الأول، وبعدها باقي المكتبات، وبعدها الملفات الكبيرة والخطوط.
- **شريط تقدّم واحد فوق كل الصفحات** (الرئيسية وغيرها): بيكتب «جاري تحميل: كذا»، حجمه بالميجا، فاضل منه كام %، و«تم 2 من 5»، وتحته بروجرس بار عام واحد بيبيّن فاضل كام % من الكل. بيختفي لوحده لما كل حاجة تخلص.
- **اللي بيفشل بيتعدّى**: التنزيل بيكمّل على اللي بعده، وفي الشريط بيظهر «فشل — تحمّله تاني؟» وزرار «تحميل». لو دوست وفشل تاني بيظهر ✕ صغير تخفيه.
- **يوتيوب من غير تسجيل دخول**: الرئيسية والبحث والأقسام (الرائج وغيره) بتشتغل من غير ما تسجّل. المحتوى على حسب **البلد المسجّل عليه الموبايل** (شريحة الخط، وبعدها الشبكة، وبعدها إعدادات الجهاز) — موبايل مصري يجيب مصر. تسجيل الدخول بقى اختياري (للاشتراكات والتوصيات على ذوقك).
- **لو دخلت يوتيوب ومكتبته لسه ما نزلتش**: بتظهرلك رسالة «مكتبة يوتيوب لسه ما نزلتش — فاضل كذا ميجا (نزل كذا%)»، والتنزيل بيتقدّم لأول الطابور، والصفحة بتشتغل لوحدها أول ما يخلص.

## 🐞 اتصلح
- كارت «تحميلات أول تشغيل» في مركز الموديلات بقى بيعرض الحالة الحقيقية (نسبة / مستني دوره / فشل) وبيعيد التحميل بالتتابع.

## ⚠️ خد بالك
- تحميلات المشغّل والتلفزيون ماتغيّرتش.
- الشريط مابيظهرش على التلفزيون ولا في شاشة المشغّل بملء الشاشة.
- لو الرئيسية العامة طلعت فاضية، ابعتلي سطور «YtNp:guestHome» من 📜 اللوج.

<details><summary>التفاصيل التقنية</summary>
المالك الجديد: FrQueue (طابور واحد + شريط الواجهة؛ مفاتيح lib:ID · asset:NAME · fonts؛ الأولوية J2V8 ثم adblockrust ثم ass ثم mlkit ثم big-assets ثم الخطوط).
NativeLibs.fetchDirect / BigAssets.fetchOne / FontStore.fetchAll = تنزيل مباشر بتقدّم (بدل ClintDownloadManager)؛ NativeLibs.download وBigAssets.downloadMissing وFontStore.sync وautoStart بقوا بيدخلوا الطابور.
YtLocale.gl = شريحة ← شبكة ← Locale (والإعداد yt_gl بيغلب)؛ MtYt.applyCountry بيظبط LocaleManager بعد boot. YtMtFeed.guestOk (المحرك مفعّل + J2V8 موجودة) بيفتح الرئيسية والأقسام من غير حساب؛ YtNp.guestHome احتياطي بحث لو الرئيسية فاضية ومفيش سجل ولا اشتراكات.
قرار الرئيسية للضيف: YtProUi.openTab(0) (usable() || guestOk()). ملف جديد: FrQueue.kt (اتضاف في kt_manifest.txt).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2077.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BigAssets.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/FirstRun.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/FrQueue.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MtYt.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NativeLibs.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Startup.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtLocale.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtMtFeed.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtNp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/YtProUi.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2076-run517` (للرجوع: Actions ← Rollback)
