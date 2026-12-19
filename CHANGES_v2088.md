# Joyboy v2088 — الفيديو الواحد كارت واحد + كارت زيادة أقل في Recents (فوق v2087)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- **نفس الفيديو كان بيظهر مرتين في «الوسائط المكتشفة»** (واحد بـ5-6 جودات وواحد بجودتين، بنفس المدة والحجم). دلوقتي لو الاتنين على نفس الصفحة ومدتهم متقاربة وفيهم جودة مشتركة، بيتحسبوا فيديو واحد: الجودات المكررة بتختفي، واللي زيادة بتتضاف للكارت الأكبر. شارة العدّاد بتتحسب بنفس الطريقة.
- **تبديل الجودة جوه المشغّل:** لما الفيديو يبقى كارت واحد بكل جودات، المشغّل بياخد كل الجودات بدل ما ياخد الجودتين بس، فزرار الجودة بيفضل شغّال.
- **صفحات «الفتح السريع» (Custom Tab) كانت بتعمل كارت تاني في Recents** جنب الصفحة العادية. دلوقتي مش بتظهر في Recents، فيفضل كارت واحد بس.

## ⚠️ خد بالك
- الدمج محافظ: لو المدة مش معروفة لأي من الاتنين أو مفيش جودة مشتركة، الكروت بتفضل منفصلة.
- لو كارت تاني لسه بيظهر في Recents بعد كده، قولي الصفحة اتفتحت إزاي (لينك من تطبيق تاني ولا من جوه المتصفح).

<details><summary>التفاصيل التقنية</summary>
المالك: mergeSameVideoGroups (MediaCaptureCombinations.kt) — قرار «نفس الفيديو» الوحيد؛ اتنادى من MediaCaptureDialog (قبل buildVideoOptions) ومن visibleVideoCount. CustomTabActivity: excludeFromRecents في AndroidManifest بتاع clint.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2088.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   clint/src/main/AndroidManifest.xml
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureCombinations.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/mediacapture/MediaCaptureDialog.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2087-run529` (للرجوع: Actions ← Rollback)
