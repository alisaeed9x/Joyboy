# Joyboy v2308 — كروت تحت شريط التلفزيون (فوق v2307)

> **ما اتجرّبش على جهاز.**

## 🐞 اتصلح
- تلفزيون: سهم «تحت» من أزرار التشغيل ماكانش بيوصل لـ«شاهد أيضاً» و«اشتراكاتك» والباقي → بقى بينزل لهم.

## ✨ جديد
- تلفزيون: لما تدوس على «شاهد أيضاً» أو «اشتراكاتك» أو «أكمل المشاهدة» أو «فيديوهات القناة»، الفيديوهات بتظهر كروت بصور تحت الشريط.
- «رجوع» بيقفل الكروت الأول، وتاني مرة يقفل الشريط.

## ⚠️ خد بالك
- جرّب بالريموت: تحت ← التبويبات ← OK ← يمين وشمال في الكروت ← رجوع.

<details><summary>التفاصيل التقنية</summary>
TvPlayerBar.kt (openCards، moveUp، moveDown، closeCards)، Player.kt (tvTabRows، dispatch، onBackPressed).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2308.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvPlayerBar.kt
✏️ عدّل:   docs/HANDOFF.md
✏️ عدّل:   docs/PLAYER_FEATURE_MATRIX.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2307-run743` (للرجوع: Actions ← Rollback)
