# Joyboy v2214 — ريموت التلفزيون على هوت سبوت الموبايل (فوق v2213)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ الجديد
- افتح الهوت سبوت من الموبايل ووصّل التلفزيون عليه، والريموت بيلاقيه ويتصل عادي (من غير راوتر).

## 🐞 اتصلح
- «تحميل» اللينك كان بيقول «التحميل اتشال» → لينك الفيديو/الصوت المباشر بيروح لمركز التحميل، وغيره بيتفتح في المتصفح.
- صفوف الإشعارات في سكنات التلفزيون كانت ما بتعملش حاجة → بتعرض نص الإشعار كامل.

<details><summary>التفاصيل التقنية</summary>
RemoteClient.Lan (واجهات الشبكة المحلية بس، من غير rmnet)، TvModeFab.onWifi، TypeServer.ip، Links.download، TvSkinGlass، TvSkinHub.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2214.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Links.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/RemoteClient.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvModeFab.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvSkinGlass.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvSkinHub.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TypeServer.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2213-run657` (للرجوع: Actions ← Rollback)
