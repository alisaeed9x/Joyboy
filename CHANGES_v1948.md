# Joyboy v1948 — تشغيل فيديو المتصفح بمحرّك Clint الأصلي · الشريطين زجاج فوق الصفحة والسجل (فوق v1947)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **تشغيل/ترجمة في Joyboy للفيديو الملقوط**: قارنت بريبو ClintBrowser الأصلي، ولقيت إن قايمة الجودات والتلات نقط (تشغيل · Lucky · تنزيل) نفس كود الأصل بالظبط، والفرق الحقيقي في **طريقة جلب الفيديو من النت**: الأصل بيستخدم OkHttp بتاع Clint، ومشغّل Joyboy كان بيستخدم محرّك تاني (HttpURLConnection) وبعض المواقع بترفضه. دلوقتي أي فيديو جاي من المتصفح بيتشغّل في Joyboy بنفس محرّك الأصل ونفس الهيدرز.
- **خلفية الشريطين في المتصفح والسجل**: كانت صف مصمت تحت الصفحة. دلوقتي الشريطين بيطفوا فوق الصفحة بخلفية زجاجية شفافة زي صفحة الميديا.

## ⚠️ خد بالك
- الصفحة بتعدّي تحت الشريطين؛ لو حاجة في آخر الصفحة اتغطّت اسحب الصفحة لفوق شوية.
- لو شريط العنوان مش فوق (تحت أو مقسوم) الشريطين فاضلين صف تحت الصفحة زي الأول عشان مايغطّوش أدوات المتصفح.
- لو فيديو لسه مش بيشتغل في Joyboy: افتح 📜 اللوج وابعت سطور 🌐❌ و ❌.

<details><summary>التفاصيل التقنية</summary>

- `JoyHost.okDsf`: `OkHttpDataSource.Factory(ClintDownloadManager.httpClient)` مع UA منفصل زي `createMediaPreviewDataSourceFactory` في الأصل.
- `Player.cachedDsf`: لو `browserhdrs` بيستبدل المصدر بـ`okDsf` (النقطة الوحيدة اللي كل مصادر الشبكة بتعدّي عليها) ولو رجع null بيكمّل بالمصدر القديم.
- `JoyHost.wrap`: `FrameLayout` والشريطين `Gravity.BOTTOM` لما `address_bar_position == top`.
- `JoyboyBrowserBar.capsule`: لون الكبسولة بـalpha `0xCC`.
- `HistRails`: القايمة + الكبسولة في `FrameLayout` وحشو سفلي 96dp (`clipToPadding=false`).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1948.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HistRails.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1947-run458` (للرجوع: Actions ← Rollback)
