# Joyboy v2332 — من غير لفّة بورتريه بين فيديو وفيديو (فوق v2331)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- يوتيوب على الموبايل: لما تنقل للفيديو التالي والشاشة بالعرض كانت بتلف طولي ثانية وترجع ← بقى الفيديو بيتبدّل في نفس الشاشة.
- التلفزيون: الواجهة كانت بتتقلب بالطول كام ثانية وقت التنقل ← المشغّل بقى ممنوع يطلب الوضع الطولي على التلفزيون.

## ⚠️ خد بالك
- جرّب: التالي من القايمة، والتالي التلقائي، وأنت ملء الشاشة وفي صفحة الفيديو. وعلى التلفزيون فيديو عرضي وبعده شورتس.
- المشغّل العادي بتاع يوتيوب (مش من صفحة الفيديو) على الموبايل ما اتغيّرش.

<details><summary>التفاصيل التقنية</summary>
Player.kt: playNextYt (ytPage ← openYtPageVideo)، setRequestedOrientation override.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2332.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   docs/OPEN.md
✏️ عدّل:   docs/PLAYER_FEATURE_MATRIX.md
➕ أضاف:  docs/refs/mini-player/mini-player-v1.html
➕ أضاف:  docs/refs/mini-player/mini-player-v2.html
➕ أضاف:  docs/refs/mini-player/mini-player-v3.html
➕ أضاف:  docs/refs/mini-player/mini-player-v4.html
➕ أضاف:  docs/refs/mini-player/mini-player-v5.html
➕ أضاف:  docs/refs/mini-player/mini-player-v6.html
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2331-run756` (للرجوع: Actions ← Rollback)
