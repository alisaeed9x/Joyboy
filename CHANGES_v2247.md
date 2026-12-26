# Joyboy v2247 — الشريط السفلي الزجاجي (فوق v2246)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- الشريط اللي تحت بقى كبسولة زجاج بلمعة، وفيها تجويف وفقاعة بلون البرنامج بتتحرك للزرار اللي تدوس عليه.
- تقدر تسحب بصباعك على الشريط: الفقاعة تمشي معاك بهزة خفيفة، ولما تسيب يفتح أقرب زرار.
- نفس الشكل في الشاشات اللي فيها الشريط (ميديا، يوتيوب، المتصفح، الملفات، التنزيلات، السجل).

## ⚠️ خد بالك
- أيقونات الشريط وأساميها وعدّاد النت زي ما هي، مش أيقونات الفيديو المرسومة.
- الشريط بقى شفاف شوية زي الفيديو، وأعلى سنة عشان مكان الفقاعة.
- التلفزيون وشريط التابلت الجانبي زي ما هما.
- جرّب: السحب، الوضع الفاتح، وإن مفيش حاجة متغطية فوق الشريط.

<details><summary>التفاصيل التقنية</summary>
GlassNavPainter.kt (GlassNavBar) بدل NotchBar.kt · BottomNav: notchApply/notchPlace/floatGlass/bareHost والسحب · DownloadsActivity: ارتفاع الشريط.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2247.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/GlassNavPainter.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/NotchBar.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/downloads/DownloadsActivity.kt
✏️ عدّل:   docs/OPEN.md
➕ أضاف:  docs/refs/glass-nav/SPEC.md
➕ أضاف:  docs/refs/glass-nav/frames.jpg
➕ أضاف:  docs/refs/glass-nav/kotlin/GlassNavPainter.kt
➕ أضاف:  docs/refs/glass-nav/kotlin/Preview.kt
➕ أضاف:  docs/refs/glass-nav/kotlin/Shim.kt
➕ أضاف:  docs/refs/glass-nav/preview.html
➕ أضاف:  docs/refs/liquid-download/1.jpg
➕ أضاف:  docs/refs/liquid-download/2.jpg
➕ أضاف:  docs/refs/liquid-download/3.jpg
➕ أضاف:  docs/refs/liquid-download/4.jpg
➕ أضاف:  docs/refs/liquid-download/6.jpg
➕ أضاف:  docs/refs/liquid-download/8.jpg
➕ أضاف:  docs/refs/liquid-download/SPEC.md
➕ أضاف:  docs/refs/video-fast-start.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2246-run690` (للرجوع: Actions ← Rollback)
