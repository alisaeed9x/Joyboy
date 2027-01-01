# Joyboy v1976 — شريط الأدوات رجع تحت من غير بلور + زرار التحميل بعدّاد أحمر (فوق v1975)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **شريط الأدوات كان طالع فوق وعامل بلور على الشاشة كلها** في المتصفح ومركز التحميل (من نسخة 1954). السبب كان طبقة البلور بتاعة الكبسولة بتتمدّد على ارتفاع الشاشة كله فبتزق الأزرار فوق وتغطّي الصفحة. الطبقة دي اتشالت خالص، والشريطين رجعوا تحت زي صفحة الميديا.
- **البلور اتلغى من الشريط**: الكبسولة دلوقتي شفافة شوية بس (من غير أي بلور)، والصفحة باينة من تحتها.

## ✨ جديد
- **زرار ⬇ «التحميل» في الشريط السفلي**، بين «السجل» و«الداتا»: بيفتح مركز التحميل على طول. موجود في الميديا والمتصفح ومركز التحميل (وهو متظلّل جوه مركز التحميل).
- **عدّاد أحمر على زرار التحميل** زي بتاع يوتيوب بالظبط: بيعرض كام تحميل شغّال أو مستني دلوقتي (1 · 2 · 3…) وبيختفي لما مفيش.

## ⚠️ خد بالك
- لو كنت مخصّص ترتيب الشريط قبل كده، زرار التحميل بيتضاف لوحده بعد «السجل» ومش بيغيّر باقي اختياراتك. وحدّ الشريط في التخصيص بقى 8 أزرار.
- مش بيظهر على التلفزيون.

<details><summary>التفاصيل التقنية</summary>

- `JoyboyBrowserBar.capsule`: شلت `JoyFrost` (View بـ match_parent جوه FrameLayout wrap_content بياخد ارتفاع الشاشة كله في القياس الأول ← الكبسولة كلها بقت بحجم الشاشة والـRenderEffect blur مغطّي الصفحة). لون الكبسولة alpha 0x8C. `JoyApp.glassSource` بقى بيرجّع null من غير attach. ملف `JoyFrost.kt` فضل من غير استخدام.
- `BottomNav`: `DL = 21` + عنصر جديد في `DEFS` + `BAR_ORDER` (`HIST, DL, NET`) + فرع الدوسة (بيفتح `DownloadsActivity`، ومش بيعمل حاجة لو إحنا فيها أصلًا) + `startLiveDl()` (بادج th.danger كل ثانية من `ClintDownloadManager.downloadsFlow` بحالات `RUNNING_OR_QUEUED`) + استبعاده على التلفزيون في `normalOrder0`.
- `NavCustom`: `withDl` (نفس فكرة `withHist`) · `BAR_OPTS` فيه «التحميل» · `BAR_MAX` 7 ← 8.
- `DownloadsActivity.DownloadsJoyBar`: active = 21 بدل -1.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1976.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NavCustom.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsActivity.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1975-run465` (للرجوع: Actions ← Rollback)
