# Joyboy v1990 — انتقال الصفحات: تلاشي + إزاحة 12dp، من غير تكبير

## اتغير
- التنقل بين الصفحات بقى أخف وأسرع: الصفحة الجديدة بتظهر بتلاشي وإزاحة صغيرة في اتجاه الحركة، والصفحة القديمة بتختفي بتلاشي بس.
- الحركة بقت 160ms بدل ما كانت أطول، والتكبير اتشال من كل الصفحات.
- نفس الحركة بقت على المتصفح والتحميلات كمان، مش على تبويبات الميديا بس.

<details>
<summary>تفاصيل تقنية</summary>

- `Motion.kt` — `tabEnter`/`tabExit` اتشالوا وبدالهم `pagePrepare` (alpha 0 + 12dp) · `pageIn` (alpha→1, translationX→0) · `pageOut` (alpha→0 بس). المدة `PAGE_MS = 160` والمنحنى `PathInterpolator(0,0,0.2,1)`. مفيش `scaleX/scaleY` في أي واحدة، ومسار `MtGlass.frostIn` (اللي كان بيستخدم تكبير) اتشال من الانتقال.
- `Main.kt` — `showTabFn`: الانتقال بيبدأ قبل أي شغل تقيل (بناء/تحديث الصفحة) عشان أول فريم يرسم فورًا، والصفحة الداخلة بتتحط `VISIBLE` بـ`alpha = 0` بدل `INVISIBLE→VISIBLE`. `vis()` بتستثني الصفحة الخارجة من التخفي لحد ما التلاشي يخلص.
- `NavAnim.kt` — `take`/`peek`: `overridePendingTransition` بقى بيستخدم `R.anim.page_in_left`/`page_in_right` حسب اتجاه الحركة + `R.anim.page_out` بدل `0,0`.
- `NavSnap.kt` — تلاشي اللقطة بقى alpha بس 160ms بمنحنى `(0,0,0.2,1)`، وكان بينزلق 10dp وبيقعد 240ms.
- `res/anim/page_ease.xml` · `page_in_left.xml` · `page_in_right.xml` · `page_out.xml` — جديدة.
- `Main.kt` — `openClintDownloads` بيسلّح `NavAnim.set(curTab, 5)` عشان صفحة التحميلات تاخد نفس الانتقال.

</details>
