# v19.03 — تنضيف: أشكال لودر MeeTube اتشالت من الموارد

بعد ما اللودر بقى شكل واحد (v19.01)، الملفات القديمة كانت لسه في الموارد بدون أي استخدام.

- **اتشالوا**: `avd_neon_ring` · `avd_frosted_ring` · `avd_frosted_cookie` · `avd_liquid_ring` · `avd_glass_orb` · `avd_glass_orbit` · `avd_morphing_blob` · `meetube_loader` · `animator/neon_arc` · النص `neon_ring_path`.
- **المرجع اللي كان معلّق عليهم**: سمة الثيم `meetubeLoader` (اللي بتستخدمها أنماط `ProgressBar` كـ`indeterminateDrawable`) بقت تشاور على `@drawable/joy_ring_loader` — نفس حلقة نقط ويندوز 8.1 اللي في السبينر، فالـProgressBar الافتراضي في التطبيق بقى بنفس الشكل.
- مفيش أي مسار معلّق: كل ملف اتشال مكنش بيستخدمه غير اللي اتشال معاه.

## ⚠️ ملاحظة
- مفيش تشغيل على جهاز — كومبايل CI + البوابات (AAPT هيفشل لو فيه مرجع ناقص).
