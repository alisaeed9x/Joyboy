# Joyboy v2014 — حركة دخول واحدة لكل الصفحات

## تحسين
- كل صفحة بتدخل بنفس الحركة بالظبط: تلاشي + ١٢ نقطة، زي صفحة الميديا. اتشالت حركة انزلاق الشاشة اللي كانت بتيجي من جنب، وحركة التكبير.

<details>
<summary>تفاصيل تقنية</summary>

- `NavAnim.kt:26-28` — `inAnim()` بقى دايمًا `R.anim.page_in_left` (كان بيختار يمين/شمال حسب اتجاه الحركة).
- `NavAnim.kt:16-22` — الحقول `enter`/`exit` الميتة (كانت بتشاور على `joy_zoom_in` و`act_stay`) اتشالت.
- `FileManager.kt:173` — خروج شاشة الملفات بقى `R.anim.page_out` (تلاشي) بدل `act_exit`.
- `app/src/main/res/anim/act_enter.xml` · `joy_zoom_in.xml` · `page_in_right.xml` — اتحذفوا (مفيش أي مرجع ليهم بعد التغيير).
- مسارات الدخول كلها بقت على نفس الدالة: تبويبات Main عبر `Motion.pagePrepare/pageIn` (`Main.kt:885-891`)، المتصفح ومركز التحميل وشاشة الملفات عبر `NavAnim.take` (`NavAnim.kt:34-40`) مع `Main.startActivity` (`Main.kt:2123-2133`).
- المشغّل (Player) لسه بترانزيشن مختلفة — بطلب علي القديم (فتح/قفل فوري ليوتيوب، ومش من ضمن الصفحات اللي طلبها).

</details>
