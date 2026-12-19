# Joyboy v2081 — المتصفح: كبسولات من غير أسود ورا + العنوان في كبسولة + شيل فراغ الكيبورد (فوق v2080)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **الفراغ الكبير مع الكيبورد**: وانت بتكتب في البحث كان بيفضل فراغ أسود ~340px بين شريط العنوان والكيبورد (مكان كبسولتين الأدوات كان متحجز). دلوقتي كبسولتين الأدوات بيتخبّوا لوحدهم لما الكيبورد يظهر (وبيرجعوا بعده)، وشريط العنوان بيقعد على الكيبورد مباشرة.
- **الخلفية السودا ورا الأشرطة**: الكبسولات التلاتة (العنوان + الأدوات + التنقل) بقت عايمة فوق الصفحة نفسها من غير صف ولا خلفية صلبة ورا.

## ✨ جديد
- **شريط العنوان في كبسولة واحدة** (⋮ · عدد التبويبات · اللينك · الهوم) بنفس شكل وعرض وجلاس كبسولتين الأدوات اللي تحتها.
- **زرار الإخفاء (⌄/⌃)** بقى جوه كبسولة العنوان بين زرار الرقم (عدد التبويبات) والتلات نقط، بدل المقبض العريض اللي كان فوق الشريط (اتشال). بيخفي كبسولتين الأدوات والتنقل، وكبسولة العنوان بتفضل (ومعاها الزرار) عشان ترجّعهم.

## ⚠️ خد بالك
- الصفحة بقت ماشية تحت الكبسولات (زي وضع العنوان فوق): آخر ~ربع شاشة من الصفحة ممكن تتغطى بالكبسولات؛ اخفيهم بزرار ⌄ لو محتاج تشوفه.
- وضع العنوان فوق ماتغيّرش.

<details><summary>التفاصيل التقنية</summary>
JoyHost.wrap: بقى نفس تخطيط الطفو للوضعين (content + barsBox فوقه) + مستمع إنسِتس الكيبورد (isVisible(ime)) بيخبّي brBar/joyBar؛ floatingBottom/onBarsHeight/capsuleFill/capsuleStroke جداد؛ toolbarHidden بيخبّي الكبسولتين (وضع العنوان تحت). MainScreen.BottomToolbar: من غير background صلب ولا BarsHandle، bottomPadding = max(ime, joyBarsPx أو شريط النظام)، bottomBarFullHeightPx=0 (الصفحة full-bleed). AddressBarRow: كبسولة (isBottomBar && !isWebApp) + زرار إخفاء قبل MENU. MainUiState: joyBarsPx/joyBarsHidden.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2081.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyboyBrowserBar.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/AddressBarComposables.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainScreen.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainUiState.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2080-run522` (للرجوع: Actions ← Rollback)
