# Joyboy v2080 — شريط العنوان كبسولة صغيرة + المقبض فوقه + شيل الأسود (فوق v2079)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- ورا شريط العنوان وشريطي الأدوات في المتصفح كان أسود؛ بقى بلون الصفحة نفسها زي باقي الشاشات.
- المساحة الفاضية الكبيرة تحت شريط العنوان لحد المقبض اتشالت (كانت مساحة النظام متحسبة مرتين).

## ✨ جديد
- شريط العنوان بقى كبسولة مدوّرة صغيرة بنفس عرض ودوران شريط أدوات المتصفح (مش واصلة لآخر الشاشة).
- ارتفاع شريط العنوان اتصغّر (38 بدل 48).
- مقبض الإخفاء/الإظهار بقى فوق شريط العنوان مباشرة (مش بين العنوان والأدوات)، وبيفضل ظاهر لما الشريطين يتخفّوا.

## ⚠️ خد بالك
- لو شريط العنوان فوق (من إعدادات المتصفح) المقبض بيفضل مكانه القديم فوق الأدوات.

<details><summary>التفاصيل التقنية</summary>
MainScreen: SideEffect بيحط window background = colors.surface (غير webapp)، BottomToolbar: bottomPaddingPx=rawImePx وtranslationY بيسيب 18dp للمقبض، BarsHandle جديد، systemNavPx=0 لغير webapp. AddressBarRow: لو isBottomBar && !isWebApp ← padding 12/2/6 وRoundedCornerShape(26) وارتفاع 38. JoyHost.wrap: المقبض View بس لو addrTop، وJoyHost.toolbarHidden hook بيخفي brBar من مقبض Compose.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2080.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/AddressBarComposables.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainScreen.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2079-run521` (للرجوع: Actions ← Rollback)
