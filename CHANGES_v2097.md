# Joyboy v2097 — الأحمر يرجّع الهوم + إصلاح الهوم والبحث + الفيديو الواحد كارت واحد (فوق v2096)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **الأحمر 🚨 كان بيرجّعك لجوجل:** دلوقتي بعد ما يقفل كل التابات ويمسح الأثر بيفتح **صفحة الهوم** (نفس اللي بيفتحها زرار الهوم) مش جوجل.
- **خانة «ابحث في Google أو اكتب عنوان» كانت بتختفي تحت الأشرطة:** بعد ما تدوس عليها وتنزّل الكيبورد كانت بتنزل تحت كبسولتين Joyboy. دلوقتي بتفضل فوقهم.
- **المفضلة كانت بتتخبّى تحت الأشرطة:** أزرار (الإشارات المرجعية · السجل · التنزيلات · التصفح المخفي) اتنقلت **فوق الأيقونة** اللي فوق «طاب يومك»، فبقى فيه مساحة أكتر للمفضلة وهي بتتسكرول.
- **نفس الفيديو كان لسه بيظهر كذا مرة** (واحد بـ5-6 جودات وواحد بجودة واحدة 240 نفسها): الفيديو المباشر (من غير قايمة جودات) كان مستبعد من الدمج خالص. دلوقتي بيتدمج مع الكارت الأكبر لو على نفس الصفحة ومدته متقاربة، أو لو مدته مجهولة وجودته موجودة أصلًا في الكارت. والجودة المكررة بتتشال، فيظهر فيديو واحد بكل جوداته.

## ⚠️ خد بالك
- جرّب: صفحة فيها فيديو، افتح «الوسائط المكتشفة» وشوف إنه كارت واحد؛ دوس الأحمر وشوف الهوم؛ دوس على خانة البحث ونزّل الكيبورد.
- لو فيديوهين مختلفين على نفس الصفحة ليهم نفس المدة بالثانية هيتدمجوا (نادر).

<details><summary>التفاصيل التقنية</summary>
JoyHost.panic(landUrl) + MainActivity.panicSession: getHomepageUrl(false) بدل google (pendingUrl والتأكيد بعد 3ث كمان؛ tab.url وuiState.isHomePage). ClintHome: actionsOnTop (غير الديسكتوب) بيرسم HomeQuickActions قبل الـhero ويشيل بلوك ACTIONS من القايمة. MainScreen: navBarPaddingPx للـSearchOverlay = max(navBar, joyBarsPx). MediaCaptureCombinations.mergeSameVideoGroups: mergeKeyOf (groupUrl أو ~id)، samePage بتقبل صفحة فاضية، مطابقة المدة أو (مدة مجهولة + ارتفاعات محتواة)، realOf للمفتاح الأساسي المباشر. مفيش ملف kt جديد ولا مفتاح Cfg جديد؛ الطوارئ ما بتسجّل أثر جديد.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2097.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/JoyHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainActivity.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/MainScreen.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/home/ClintHome.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureCombinations.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2096-run538` (للرجوع: Actions ← Rollback)
